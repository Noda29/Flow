package app.flow.learning.application;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.LessonRepository;
import app.flow.shared.error.NotFoundException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only course queries. Public entry point of the learning module for other modules (e.g. tasks). */
@Service
public class CourseQueryService {

    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final StaffDirectory staff;

    public CourseQueryService(CourseOfferingRepository courses, LessonRepository lessons, StaffDirectory staff) {
        this.courses = courses;
        this.lessons = lessons;
        this.staff = staff;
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

    /** Whether the lesson exists, belongs to the course and is graded (lab, exam). */
    @Transactional(readOnly = true)
    public boolean isGradedLessonOf(Long lessonId, Long courseId) {
        return lessons.findById(lessonId)
                .map(lesson -> lesson.isGraded() && lesson.getCourse().getId().equals(courseId))
                .orElse(false);
    }
}
