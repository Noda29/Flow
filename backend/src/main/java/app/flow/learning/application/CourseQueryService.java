package app.flow.learning.application;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.error.NotFoundException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only course queries. Public entry point of the learning module for other modules (e.g. tasks). */
@Service
public class CourseQueryService {

    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final StudyGroupRepository groups;
    private final StaffDirectory staff;

    public CourseQueryService(
            CourseOfferingRepository courses,
            LessonRepository lessons,
            StudyGroupRepository groups,
            StaffDirectory staff) {
        this.courses = courses;
        this.lessons = lessons;
        this.groups = groups;
        this.staff = staff;
    }

    /** Groups in which the teacher teaches at least one course. */
    @Transactional(readOnly = true)
    public Set<Long> groupIdsTaughtBy(Long teacherId) {
        return courses.findByTeacherId(teacherId).stream()
                .map(c -> c.getGroup().getId())
                .collect(Collectors.toSet());
    }

    /** id -> code («D-23-2») of the given groups; unknown ids are absent. */
    @Transactional(readOnly = true)
    public Map<Long, String> groupCodes(Collection<Long> groupIds) {
        return groups.findAllById(groupIds).stream().collect(Collectors.toMap(StudyGroup::getId, StudyGroup::getCode));
    }

    /** Ids of every study group (for an administrator looking at all of them). */
    @Transactional(readOnly = true)
    public Set<Long> allGroupIds() {
        return groups.findAll().stream().map(StudyGroup::getId).collect(Collectors.toSet());
    }

    /** Groups the curator is responsible for. */
    @Transactional(readOnly = true)
    public Set<Long> groupIdsCuratedBy(Long curatorId) {
        return groups.findByCuratorId(curatorId).stream().map(StudyGroup::getId).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public CourseView getById(Long courseId) {
        List<CourseView> found = findByIds(Set.of(courseId));
        if (found.isEmpty()) {
            throw new NotFoundException("Курс " + courseId + " не найден");
        }
        return found.getFirst();
    }

    /** Batch lookup (two queries in total); unknown ids are simply absent. */
    @Transactional(readOnly = true)
    public List<CourseView> findByIds(Collection<Long> courseIds) {
        List<CourseOffering> found = courses.findByIds(Set.copyOf(courseIds));
        Map<Long, String> names = staff.namesOf(StaffDirectory.teacherIds(found, CourseOffering::getTeacherId));
        return found.stream()
                .map(course -> CourseView.of(course, names.get(course.getTeacherId())))
                .toList();
    }

    /** Every course of the study group, with its teacher's name. */
    @Transactional(readOnly = true)
    public List<CourseView> findByGroup(Long groupId) {
        List<CourseOffering> found = courses.findByGroupIds(Set.of(groupId));
        Map<Long, String> names = staff.namesOf(StaffDirectory.teacherIds(found, CourseOffering::getTeacherId));
        return found.stream()
                .map(course -> CourseView.of(course, names.get(course.getTeacherId())))
                .toList();
    }

    /** Whether the lesson exists, belongs to the course and is graded (lab, exam). */
    @Transactional(readOnly = true)
    public boolean isGradedLessonOf(Long lessonId, Long courseId) {
        return lessons.findById(lessonId)
                .map(lesson -> lesson.isGraded() && lesson.getCourse().getId().equals(courseId))
                .orElse(false);
    }
}
