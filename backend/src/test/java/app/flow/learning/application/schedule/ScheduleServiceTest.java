package app.flow.learning.application.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.StaffDirectory;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.SchedulePeriod;
import app.flow.learning.domain.StudyGroupRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScheduleServiceTest {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");

    private final LessonRepository lessons = mock(LessonRepository.class);
    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);

    @Test
    void should_failAtStartup_when_aRoleHasNoPolicy() {
        List<ScheduleScopePolicy> onlyStudents = List.of(new StudentSchedulePolicy());

        assertThatThrownBy(() -> new ScheduleService(onlyStudents, lessons, courses, staff, Clock.systemUTC(), BISHKEK))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TEACHER");
    }

    @Test
    void should_useTodayInCollegeZone_when_dateOmitted() {
        // 19:30 UTC on May 19 is already 01:30 on May 20 in Bishkek.
        Clock clock = Clock.fixed(Instant.parse("2026-05-19T19:30:00Z"), ZoneOffset.UTC);
        ScheduleService service = new ScheduleService(allPolicies(), lessons, courses, staff, clock, BISHKEK);
        when(staff.user(10L)).thenReturn(new UserView(10L, "s@flow.kg", "С", Role.STUDENT, 7L));
        when(lessons.findForGroupsInPeriod(anyCollection(), any(), any())).thenReturn(List.of());
        when(staff.namesOf(anyCollection())).thenReturn(Map.of());

        ScheduleView view = service.schedule(10L, null, SchedulePeriod.DAY, null);

        assertThat(view.from()).isEqualTo(Instant.parse("2026-05-19T18:00:00Z"));
        assertThat(view.to()).isEqualTo(Instant.parse("2026-05-20T18:00:00Z"));
    }

    private List<ScheduleScopePolicy> allPolicies() {
        return List.of(
                new StudentSchedulePolicy(),
                new TeacherSchedulePolicy(),
                new CuratorSchedulePolicy(mock(StudyGroupRepository.class)),
                new AdminSchedulePolicy());
    }
}
