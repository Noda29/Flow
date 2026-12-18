package app.flow.learning.application;

import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.AttendanceSummary;
import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentLedger;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only attendance and tuition figures of many students at once, the public entry point of learning for other
 * modules (the assistant's risk radar). Two queries in total, whatever the number of students. Access control is the
 * caller's job: this service only answers for the ids it is given.
 */
@Service
public class StudentStandingService {

    private final AttendanceRepository attendance;
    private final PaymentLedger ledger;

    public StudentStandingService(AttendanceRepository attendance, PaymentLedger ledger) {
        this.attendance = attendance;
        this.ledger = ledger;
    }

    /** One standing per requested student, in the order given; unknown ids get "no marks, no debt". */
    @Transactional(readOnly = true)
    public Map<Long, StudentStanding> standingOf(Collection<Long> studentIds) {
        Set<Long> ids = Set.copyOf(studentIds);
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<AttendanceStatus>> marks = attendance.findByStudentIdIn(ids).stream()
                .collect(Collectors.groupingBy(
                        AttendanceRecord::getStudentId,
                        Collectors.mapping(AttendanceRecord::getStatus, Collectors.toList())));
        Map<Long, PaymentBalance> balances = ledger.balancesOf(ids);

        Map<Long, StudentStanding> result = new LinkedHashMap<>();
        for (Long id : studentIds) {
            PaymentBalance balance = balances.getOrDefault(id, PaymentBalance.EMPTY);
            Integer percent =
                    AttendanceSummary.of(marks.getOrDefault(id, List.of())).percent();
            result.put(id, new StudentStanding(id, percent, balance.debt(), balance.currency()));
        }
        return result;
    }
}
