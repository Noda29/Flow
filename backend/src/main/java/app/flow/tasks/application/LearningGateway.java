package app.flow.tasks.application;

import app.flow.identity.application.UserView;
import app.flow.learning.application.CourseQueryService;
import app.flow.learning.application.CourseView;
import app.flow.shared.error.ForbiddenException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * The only place where tasks talks to learning (courses, lessons), through its public application service. Also
 * answers "may this person work with this course?".
 */
@Component
public class LearningGateway {

    private final CourseQueryService courses;

    LearningGateway(CourseQueryService courses) {
        this.courses = courses;
    }

    /** 404 if the course does not exist. */
    public CourseView course(Long courseId) {
        return courses.getById(courseId);
    }

    /** Every course of the study group (empty for a student without a group). */
    public List<CourseView> coursesOfGroup(Long groupId) {
        return groupId == null ? List.of() : courses.findByGroup(groupId);
    }

    public Map<Long, CourseView> coursesByIds(Collection<Long> courseIds) {
        return courses.findByIds(courseIds).stream().collect(Collectors.toMap(CourseView::id, Function.identity()));
    }

    /** 404 if the course does not exist, 403 if somebody else teaches it. */
    public CourseView requireTaughtBy(Long courseId, Long teacherId) {
        CourseView course = courses.getById(courseId);
        if (!course.teacherId().equals(teacherId)) {
            throw new ForbiddenException("Курс " + courseId + " ведёт другой преподаватель");
        }
        return course;
    }

    /** 404 if the course does not exist, 403 unless the user teaches the course or curates its group. */
    public CourseView requireTaughtOrCuratedBy(Long courseId, Long userId) {
        CourseView course = courses.getById(courseId);
        if (!course.teacherId().equals(userId)
                && !courses.groupIdsCuratedBy(userId).contains(course.groupId())) {
            throw new ForbiddenException("Курс " + courseId + " не ваш и не относится к вашей группе");
        }
        return course;
    }

    /** 404 if the course does not exist, 403 unless the user is a student of the course's group. */
    public CourseView requireStudiedBy(Long courseId, UserView student) {
        CourseView course = courses.getById(courseId);
        if (!course.groupId().equals(student.groupId())) {
            throw new ForbiddenException("Курс " + courseId + " не относится к вашей группе");
        }
        return course;
    }

    public boolean isGradedLessonOf(Long lessonId, Long courseId) {
        return courses.isGradedLessonOf(lessonId, courseId);
    }
}
