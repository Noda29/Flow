package app.flow.learning.application.schedule;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.TimeRange;
import java.util.List;
import java.util.Set;

/**
 * What part of the timetable a viewer may see. Each variant knows which repository query answers it, so the service
 * just calls the scope (polymorphism instead of {@code if (scope is ...)}).
 */
public sealed interface ScheduleScope permits ScheduleScope.Groups, ScheduleScope.Teacher {

    List<Lesson> lessonsIn(LessonRepository lessons, TimeRange range);

    List<CourseOffering> courses(CourseOfferingRepository courses);

    /** Whether this course is inside the scope (used to guard course content such as materials). */
    boolean covers(CourseOffering course);

    static ScheduleScope groups(Set<Long> groupIds) {
        return new Groups(groupIds);
    }

    static ScheduleScope teacher(Long teacherId) {
        return new Teacher(teacherId);
    }

    /** Everything scheduled for these groups. */
    record Groups(Set<Long> groupIds) implements ScheduleScope {

        public Groups {
            groupIds = Set.copyOf(groupIds);
        }

        @Override
        public List<Lesson> lessonsIn(LessonRepository lessons, TimeRange range) {
            return lessons.findForGroupsInPeriod(groupIds, range.from(), range.to());
        }

        @Override
        public List<CourseOffering> courses(CourseOfferingRepository courses) {
            return courses.findByGroupIds(groupIds);
        }

        @Override
        public boolean covers(CourseOffering course) {
            return groupIds.contains(course.getGroup().getId());
        }
    }

    /** Everything this teacher teaches, across groups. */
    record Teacher(Long teacherId) implements ScheduleScope {

        @Override
        public List<Lesson> lessonsIn(LessonRepository lessons, TimeRange range) {
            return lessons.findForTeacherInPeriod(teacherId, range.from(), range.to());
        }

        @Override
        public List<CourseOffering> courses(CourseOfferingRepository courses) {
            return courses.findByTeacherId(teacherId);
        }

        @Override
        public boolean covers(CourseOffering course) {
            return course.isTaughtBy(teacherId);
        }
    }
}
