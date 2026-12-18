package app.flow.learning.infra;

import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.PaymentLedger;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.query.NativeQuery;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/**
 * Adapter of the {@link PaymentLedger} port: entries through Spring Data, the balance and the lock through native
 * PostgreSQL SQL on the same transaction (same EntityManager, so unflushed entries are flushed first).
 */
@Repository
class JpaPaymentLedger implements PaymentLedger {

    // SUM ... FILTER computes both totals in one pass over the student's rows (index on student_id).
    private static final String BALANCE_SQL = """
            select coalesce(sum(amount) filter (where kind = 'CHARGE'), 0)  as total_charged,
                   coalesce(sum(amount) filter (where kind = 'PAYMENT'), 0) as total_paid
            from payment_entries
            where student_id = :studentId
            """;

    // The same totals for many students at once (radar of a curator's group): one GROUP BY instead of N queries.
    private static final String BALANCES_SQL = """
            select student_id,
                   coalesce(sum(amount) filter (where kind = 'CHARGE'), 0)  as total_charged,
                   coalesce(sum(amount) filter (where kind = 'PAYMENT'), 0) as total_paid
            from payment_entries
            where student_id in (:studentIds)
            group by student_id
            """;

    // Transaction-level advisory lock keyed by the student id: released automatically at COMMIT/ROLLBACK. It locks
    // the "account", not rows, so it also serialises the very first payment when there is nothing to SELECT FOR
    // UPDATE. The application uses no other advisory locks, so the bare id cannot collide with another key.
    private static final String LOCK_SQL = "select 1 from pg_advisory_xact_lock(:studentId)";

    private final JpaPaymentEntryRepository entries;
    private final EntityManager entityManager;

    JpaPaymentLedger(JpaPaymentEntryRepository entries, EntityManager entityManager) {
        this.entries = entries;
        this.entityManager = entityManager;
    }

    @Override
    public <E extends PaymentEntry> E save(E entry) {
        return entries.save(entry);
    }

    @Override
    public List<PaymentEntry> findPageByStudent(Long studentId, int page, int size) {
        return entries.findPageByStudent(studentId, PageRequest.of(page, size));
    }

    @Override
    public long countByStudent(Long studentId) {
        return entries.countByStudentId(studentId);
    }

    @Override
    public PaymentBalance balanceOf(Long studentId) {
        Object[] row = (Object[])
                nativeQuery(BALANCE_SQL).setParameter("studentId", studentId).getSingleResult();
        return new PaymentBalance((BigDecimal) row[0], (BigDecimal) row[1]);
    }

    @Override
    public Map<Long, PaymentBalance> balancesOf(Collection<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, PaymentBalance> balances = new HashMap<>();
        for (Object row : nativeQuery(BALANCES_SQL)
                .setParameterList("studentIds", studentIds)
                .getResultList()) {
            Object[] cells = (Object[]) row;
            balances.put(
                    ((Number) cells[0]).longValue(), new PaymentBalance((BigDecimal) cells[1], (BigDecimal) cells[2]));
        }
        return balances;
    }

    @Override
    public void lockStudent(Long studentId) {
        nativeQuery(LOCK_SQL).setParameter("studentId", studentId).getSingleResult();
    }

    // Declares the table the query reads, so Hibernate flushes pending PaymentEntry inserts before running it.
    private NativeQuery<?> nativeQuery(String sql) {
        return entityManager
                .createNativeQuery(sql)
                .unwrap(NativeQuery.class)
                .addSynchronizedEntityClass(PaymentEntry.class);
    }
}
