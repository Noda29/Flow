package app.flow.learning.infra;

import app.flow.learning.domain.PaymentEntry;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Plain Spring Data part of {@link JpaPaymentLedger}; served by {@code ix_payment_entries_student_created}. */
interface JpaPaymentEntryRepository extends JpaRepository<PaymentEntry, Long> {

    @Query("select e from PaymentEntry e where e.studentId = :studentId order by e.createdAt desc, e.id desc")
    List<PaymentEntry> findPageByStudent(@Param("studentId") Long studentId, Pageable pageable);

    long countByStudentId(Long studentId);
}
