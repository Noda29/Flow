package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.RiskRadar;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.StudentRiskStatus;
import app.flow.assistant.domain.StudentRiskTotals;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseQueryService;
import app.flow.learning.application.StudentStanding;
import app.flow.learning.application.StudentStandingService;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RiskRadarServiceTest {

    private static final long CURATOR = 1L;
    private static final long ADMIN = 2L;
    private static final long OWN_GROUP = 10L;
    private static final long FOREIGN_GROUP = 20L;

    private final UserQueryService users = mock(UserQueryService.class);
    private final CourseQueryService courses = mock(CourseQueryService.class);
    private final StudentStandingService standings = mock(StudentStandingService.class);
    private final RiskScoreRepository scores = mock(RiskScoreRepository.class);
    private final RiskRadarService service = new RiskRadarService(users, courses, standings, scores);

    @BeforeEach
    void setUp() {
        when(users.getById(CURATOR)).thenReturn(new UserView(CURATOR, "c@flow.kg", "Куратор", Role.CURATOR, null));
        when(users.getById(ADMIN)).thenReturn(new UserView(ADMIN, "a@flow.kg", "Админ", Role.ADMIN, null));
        when(courses.groupIdsCuratedBy(CURATOR)).thenReturn(Set.of(OWN_GROUP));
        when(courses.groupCodes(Set.of(OWN_GROUP))).thenReturn(Map.of(OWN_GROUP, "D-23-2"));
        when(users.findStudentsByGroupIds(Set.of(OWN_GROUP)))
                .thenReturn(List.of(
                        new UserView(100L, "a@flow.kg", "Анна", Role.STUDENT, OWN_GROUP),
                        new UserView(101L, "b@flow.kg", "Бека", Role.STUDENT, OWN_GROUP)));
        when(standings.standingOf(List.of(100L, 101L)))
                .thenReturn(Map.of(
                        100L, new StudentStanding(100L, 95, BigDecimal.ZERO, "KGS"),
                        101L, new StudentStanding(101L, 55, BigDecimal.ZERO, "KGS")));
        when(scores.totalsOfStudents(List.of(100L, 101L))).thenReturn(Map.of(100L, new StudentRiskTotals(0, 0.1)));
    }

    @Test
    void should_combineRiskAttendanceAndDebt_when_curatorAsksForOwnGroups() {
        RiskRadar radar = service.radar(CURATOR, null);

        assertThat(radar.students())
                .extracting(RiskRadar.Entry::fullName, RiskRadar.Entry::status, RiskRadar.Entry::groupCode)
                .containsExactly(
                        tuple("Бека", StudentRiskStatus.CRITICAL, "D-23-2"),
                        tuple("Анна", StudentRiskStatus.OK, "D-23-2"));
        // A student without stored estimates has no risk, not an error.
        assertThat(radar.students().getFirst().signals().maxRiskProbability()).isZero();
        assertThat(radar.students().getFirst().factors()).containsExactly("Посещаемость 55%");
    }

    @Test
    void should_refuse_when_curatorAsksForForeignOrUnknownGroup() {
        assertThatThrownBy(() -> service.radar(CURATOR, FOREIGN_GROUP)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.radar(CURATOR, 999L)).isInstanceOf(ForbiddenException.class);
        verify(users, never()).findStudentsByGroupIds(any());
    }

    @Test
    void should_returnEmptyRadar_when_curatorHasNoGroupsOrGroupHasNoStudents() {
        when(courses.groupIdsCuratedBy(CURATOR)).thenReturn(Set.of());
        when(courses.groupCodes(Set.of())).thenReturn(Map.of());
        when(users.findStudentsByGroupIds(Set.of())).thenReturn(List.of());
        when(standings.standingOf(List.of())).thenReturn(Map.of());
        when(scores.totalsOfStudents(List.of())).thenReturn(Map.of());

        RiskRadar noGroups = service.radar(CURATOR, null);
        assertThat(noGroups.students()).isEmpty();
        assertThat(noGroups.summary()).isEqualTo(new RiskRadar.Summary(0, 0, 0, 0));

        when(courses.groupIdsCuratedBy(CURATOR)).thenReturn(Set.of(OWN_GROUP));
        when(users.findStudentsByGroupIds(Set.of(OWN_GROUP))).thenReturn(List.of());

        RiskRadar emptyGroup = service.radar(CURATOR, OWN_GROUP);
        assertThat(emptyGroup.students()).isEmpty();
        assertThat(emptyGroup.summary()).isEqualTo(new RiskRadar.Summary(0, 0, 0, 0));
    }

    @ParameterizedTest
    @EnumSource(
            value = Role.class,
            names = {"STUDENT", "TEACHER"})
    void should_refuse_when_viewerIsNotStaffWithGroups(Role role) {
        when(users.getById(5L)).thenReturn(new UserView(5L, "x@flow.kg", "Кто-то", role, null));

        assertThatThrownBy(() -> service.radar(5L, null)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_return404_when_adminAsksForUnknownGroup() {
        when(courses.groupCodes(Set.of(999L))).thenReturn(Map.of());

        assertThatThrownBy(() -> service.radar(ADMIN, 999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_coverAllGroups_when_adminGivesNoGroup() {
        when(courses.allGroupIds()).thenReturn(Set.of(OWN_GROUP));

        assertThat(service.radar(ADMIN, null).summary().totalStudents()).isEqualTo(2);
    }
}
