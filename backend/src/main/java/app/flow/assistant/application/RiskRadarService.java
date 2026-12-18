package app.flow.assistant.application;

import app.flow.assistant.domain.RiskRadar;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.StudentRiskSignals;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * «Радар рисков» for staff: every student of the visible groups with ML risk (assistant), attendance and tuition
 * debt (learning, through its public {@link StudentStandingService}), classified and sorted by {@link RiskRadar}.
 *
 * <p>Who sees what: a curator sees only the groups they curate (another group → 403), an administrator sees one
 * chosen group or all of them (unknown group → 404); students and teachers get 403.
 */
@Service
public class RiskRadarService {

    private static final String DEFAULT_CURRENCY = "KGS";

    private final UserQueryService users;
    private final CourseQueryService courses;
    private final StudentStandingService standings;
    private final RiskScoreRepository scores;

    public RiskRadarService(
            UserQueryService users,
            CourseQueryService courses,
            StudentStandingService standings,
            RiskScoreRepository scores) {
        this.users = users;
        this.courses = courses;
        this.standings = standings;
        this.scores = scores;
    }

    /**
     * @param groupId optional: only this group (it must be visible to the viewer); {@code null} means all visible
     *     groups
     */
    @Transactional(readOnly = true)
    public RiskRadar radar(Long viewerId, Long groupId) {
        Map<Long, String> groupCodes = courses.groupCodes(visibleGroups(viewerId, groupId));
        if (groupId != null && !groupCodes.containsKey(groupId)) {
            throw new NotFoundException("Группа " + groupId + " не найдена");
        }
        List<UserView> students = users.findStudentsByGroupIds(groupCodes.keySet());
        List<Long> studentIds = students.stream().map(UserView::id).toList();
        Map<Long, StudentStanding> standingById = standings.standingOf(studentIds);
        Map<Long, StudentRiskTotals> totalsById = scores.totalsOfStudents(studentIds);

        List<RiskRadar.Entry> entries = students.stream()
                .map(s -> new RiskRadar.Entry(
                        s.id(),
                        s.fullName(),
                        s.email(),
                        groupCodes.get(s.groupId()),
                        signals(totalsById.getOrDefault(s.id(), StudentRiskTotals.NONE), standingById.get(s.id()))))
                .toList();
        return RiskRadar.of(entries);
    }

    private Set<Long> visibleGroups(Long viewerId, Long groupId) {
        Role role = users.getById(viewerId).role();
        if (role == Role.ADMIN) {
            return groupId == null ? courses.allGroupIds() : Set.of(groupId);
        }
        if (role == Role.CURATOR) {
            Set<Long> curated = courses.groupIdsCuratedBy(viewerId);
            if (groupId == null) {
                return curated;
            }
            if (!curated.contains(groupId)) {
                throw new ForbiddenException("Радар доступен только по своим группам");
            }
            return Set.of(groupId);
        }
        throw new ForbiddenException("Радар рисков доступен куратору и администратору");
    }

    private static StudentRiskSignals signals(StudentRiskTotals totals, StudentStanding standing) {
        return new StudentRiskSignals(
                totals.highRiskTasksCount(),
                totals.maxRiskProbability(),
                standing == null ? null : standing.attendancePercent(),
                standing == null ? BigDecimal.ZERO : standing.tuitionDebt(),
                standing == null ? DEFAULT_CURRENCY : standing.currency());
    }
}
