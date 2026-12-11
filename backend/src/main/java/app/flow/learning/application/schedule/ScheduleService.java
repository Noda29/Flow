package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseView;
import app.flow.learning.application.LessonView;
import app.flow.learning.application.StaffDirectory;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.SchedulePeriod;
import app.flow.learning.domain.TimeRange;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read side of the timetable for every role. Who sees what is decided by one {@link ScheduleScopePolicy} per role
 * (Strategy); the service itself contains no role checks.
 */
@Service
public class ScheduleService {

    private final Map<Role, ScheduleScopePolicy> policies = new EnumMap<>(Role.class);
    private final LessonRepository lessons;
    private final CourseOfferingRepository courses;
    private final StaffDirectory staff;
    private final Clock clock;
    private final ZoneId zone;

    public ScheduleService(
            List<ScheduleScopePolicy> policies,
            LessonRepository lessons,
            CourseOfferingRepository courses,
            StaffDirectory staff,
            Clock clock,
            ZoneId zone) {
        policies.forEach(policy -> this.policies.put(policy.role(), policy));
        // Fail at startup, not on the first request of a user with an unhandled role.
        Set<Role> missing = EnumSet.allOf(Role.class);
        missing.removeAll(this.policies.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalStateException("No schedule policy for roles " + missing);
        }
        this.lessons = lessons;
        this.courses = courses;
        this.staff = staff;
        this.clock = clock;
        this.zone = zone;
    }

    /**
     * @param date local date in the college zone; {@code null} = today
     * @param groupId optional group filter, allowed or refused by the viewer's policy
     */
    @Transactional(readOnly = true)
    public ScheduleView schedule(Long viewerId, LocalDate date, SchedulePeriod period, Long groupId) {
        ScheduleScope scope = scopeFor(viewerId, groupId);
        LocalDate day = date != null ? date : LocalDate.now(clock.withZone(zone));
        TimeRange range = period.around(day, zone);

        List<Lesson> found = scope.lessonsIn(lessons, range);
        Map<Long, String> names = staff.namesOf(StaffDirectory.teacherIds(found, Lesson::getTeacherId));
        List<LessonView> views = found.stream()
                .map(lesson -> LessonView.of(lesson, names.get(lesson.getTeacherId())))
                .toList();
        return new ScheduleView(range.from(), range.to(), views);
    }

    /** Courses ("Предметы" tab) visible to the viewer, by the same rules as the schedule. */
    @Transactional(readOnly = true)
    public List<CourseView> courses(Long viewerId, Long groupId) {
        List<CourseOffering> found = scopeFor(viewerId, groupId).courses(courses);
        Map<Long, String> names = staff.namesOf(StaffDirectory.teacherIds(found, CourseOffering::getTeacherId));
        return found.stream()
                .map(course -> CourseView.of(course, names.get(course.getTeacherId())))
                .toList();
    }

    // Role and group come from the database, not the token: a 14-day token may outlive a group transfer.
    private ScheduleScope scopeFor(Long viewerId, Long groupId) {
        UserView viewer = staff.user(viewerId);
        return policies.get(viewer.role()).resolve(viewer, groupId);
    }
}
