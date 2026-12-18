package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentLedger;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StudentStandingServiceTest {

    private final AttendanceRepository attendance = mock(AttendanceRepository.class);
    private final PaymentLedger ledger = mock(PaymentLedger.class);
    private final StudentStandingService service = new StudentStandingService(attendance, ledger);

    private static AttendanceRecord mark(long studentId, AttendanceStatus status) {
        AttendanceRecord record = mock(AttendanceRecord.class);
        when(record.getStudentId()).thenReturn(studentId);
        when(record.getStatus()).thenReturn(status);
        return record;
    }

    @Test
    void should_computePercentAndDebt_when_studentsHaveMarksAndCharges() {
        List<AttendanceRecord> marks = List.of(
                mark(1L, AttendanceStatus.PRESENT),
                mark(1L, AttendanceStatus.LATE),
                mark(1L, AttendanceStatus.ABSENT),
                mark(1L, AttendanceStatus.EXCUSED));
        when(attendance.findByStudentIdIn(any())).thenReturn(marks);
        when(ledger.balancesOf(any()))
                .thenReturn(Map.of(1L, new PaymentBalance(new BigDecimal("30000"), new BigDecimal("10000"))));

        Map<Long, StudentStanding> standings = service.standingOf(List.of(1L, 2L));

        // Present and late attend, the excused absence does not count: 2 of 3.
        assertThat(standings.get(1L).attendancePercent()).isEqualTo(67);
        assertThat(standings.get(1L).tuitionDebt()).isEqualByComparingTo("20000");
        assertThat(standings.get(1L).currency()).isEqualTo("KGS");
        assertThat(standings.get(2L).attendancePercent()).isNull();
        assertThat(standings.get(2L).tuitionDebt()).isZero();
        assertThat(standings.keySet()).containsExactly(1L, 2L);
    }

    @Test
    void should_notQuery_when_noStudents() {
        assertThat(service.standingOf(List.of())).isEmpty();

        verify(attendance, never()).findByStudentIdIn(any());
        verify(ledger, never()).balancesOf(any());
    }
}
