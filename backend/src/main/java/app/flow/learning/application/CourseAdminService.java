package app.flow.learning.application;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Courses: which teacher teaches which subject to which group (ADMIN only). */
@Service
public class CourseAdminService {

    private final CourseOfferingRepository courses;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final StaffDirectory staff;
    private final Clock clock;

    public CourseAdminService(
            CourseOfferingRepository courses,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            StaffDirectory staff,
            Clock clock) {
        this.courses = courses;
        this.groups = groups;
        this.subjects = subjects;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional
    public CourseView create(Long groupId, Long subjectId, Long teacherId) {
        StudyGroup group =
                groups.findById(groupId).orElseThrow(() -> new NotFoundException("Группа " + groupId + " не найдена"));
        Subject subject = subjects.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Предмет " + subjectId + " не найден"));
        UserView teacher = staff.requireRole(teacherId, Role.TEACHER, "преподаватель");
        if (courses.existsByGroupAndSubject(groupId, subjectId)) {
            throw new ConflictException("Группа " + group.getCode() + " уже изучает «" + subject.getName() + "»");
        }
        CourseOffering course = courses.save(new CourseOffering(group, subject, teacherId, clock.instant()));
        return CourseView.of(course, teacher.fullName());
    }

    /**
     * Hands the course to another teacher. The database moves all lessons of the course along (ON UPDATE CASCADE) and
     * refuses if the new teacher is busy at any of those times.
     */
    @Transactional
    public CourseView reassign(Long courseId, Long teacherId) {
        CourseOffering course =
                courses.findById(courseId).orElseThrow(() -> new NotFoundException("Курс " + courseId + " не найден"));
        UserView teacher = staff.requireRole(teacherId, Role.TEACHER, "преподаватель");
        course.reassignTo(teacherId);
        try {
            courses.saveAndFlush(course);
        } catch (DataIntegrityViolationException ex) {
            throw ScheduleConflicts.translate(ex);
        }
        return CourseView.of(course, teacher.fullName());
    }

    @Transactional(readOnly = true)
    public PageResult<CourseView> list(int page, int size) {
        List<CourseOffering> found = courses.findPage(page, size);
        Map<Long, String> names = staff.namesOf(StaffDirectory.teacherIds(found, CourseOffering::getTeacherId));
        return new PageResult<>(found, page, size, courses.count())
                .map(course -> CourseView.of(course, names.get(course.getTeacherId())));
    }
}
