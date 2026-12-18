package app.flow.learning.domain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Domain port for the payment journal; implemented in {@code learning.infra}. */
public interface PaymentLedger {

    <E extends PaymentEntry> E save(E entry);

    /** One page of a student's entries, newest first. */
    List<PaymentEntry> findPageByStudent(Long studentId, int page, int size);

    long countByStudent(Long studentId);

    /** Totals over all entries of the student (zeros if there are none). */
    PaymentBalance balanceOf(Long studentId);

    /** Totals of several students in one query; students without entries are absent from the map. */
    Map<Long, PaymentBalance> balancesOf(Collection<Long> studentIds);

    /**
     * Blocks other transactions that lock the same student until the current transaction ends. Must be called inside
     * a transaction, before reading the balance that a new payment is checked against.
     */
    void lockStudent(Long studentId);
}
