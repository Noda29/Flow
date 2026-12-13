-- Tuition payments ("Оплата" tab): an append-only ledger of charges (by the administrator) and payments (by the
-- student, simulated: no real acquiring). The balance is NOT stored: it is derived data (3NF) and is computed with
-- SUM(...) FILTER (WHERE kind = ...). Concurrent payments of one student are serialised by an advisory lock in the
-- application, so two parallel payments cannot both pass the "not more than the debt" check.
CREATE TABLE payment_entries
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id   BIGINT        NOT NULL,
    student_role VARCHAR(20)   NOT NULL DEFAULT 'STUDENT',
    kind         VARCHAR(10)   NOT NULL,
    amount       NUMERIC(12, 2) NOT NULL,
    currency     VARCHAR(3)    NOT NULL DEFAULT 'KGS',
    description  VARCHAR(300),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_payment_entries_kind
        CHECK (kind IN ('CHARGE', 'PAYMENT')),
    CONSTRAINT chk_payment_entries_amount_positive
        CHECK (amount > 0),
    -- One currency: summing different currencies into one balance would be meaningless.
    CONSTRAINT chk_payment_entries_currency
        CHECK (currency = 'KGS'),
    CONSTRAINT chk_payment_entries_student_role
        CHECK (student_role = 'STUDENT'),
    CONSTRAINT fk_payment_entries_student
        FOREIGN KEY (student_id, student_role) REFERENCES users (id, role) ON DELETE CASCADE
);

-- The journal page and the balance are both read by student; newest first.
CREATE INDEX ix_payment_entries_student_created ON payment_entries (student_id, created_at DESC, id DESC);
