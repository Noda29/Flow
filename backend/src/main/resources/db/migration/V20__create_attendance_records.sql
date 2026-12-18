-- Attendance ("Посещаемость" tab): one row per student per lesson, written by the teacher of the course.
-- The attendance percentage is NOT stored: it is derived data (3NF) and is computed from the rows when it is read.
-- A student without a row for a past lesson is simply "not marked yet", not absent.
CREATE TABLE attendance_records
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lesson_id    BIGINT       NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    student_id   BIGINT       NOT NULL,
    student_role VARCHAR(20)  NOT NULL DEFAULT 'STUDENT',
    status       VARCHAR(10)  NOT NULL,
    note         VARCHAR(300),
    marked_by    BIGINT       NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_attendance_records_status
        CHECK (status IN ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')),
    CONSTRAINT chk_attendance_records_note_not_blank
        CHECK (note IS NULL OR btrim(note) <> ''),
    -- Only students have attendance; the composite FK checks the user's role.
    CONSTRAINT chk_attendance_records_student_role
        CHECK (student_role = 'STUDENT'),
    CONSTRAINT fk_attendance_records_student
        FOREIGN KEY (student_id, student_role) REFERENCES users (id, role) ON DELETE CASCADE,
    -- One mark per student per lesson: marking again updates the row (upsert), so a repeated request is idempotent.
    -- The unique index also serves "all marks of one lesson" (leading column lesson_id).
    CONSTRAINT uq_attendance_records_lesson_student
        UNIQUE (lesson_id, student_id)
);

-- "My attendance" of a student, and the FK index for the student cascade.
CREATE INDEX ix_attendance_records_student_id ON attendance_records (student_id);
-- FK index: deleting a user checks the RESTRICT on marked_by.
CREATE INDEX ix_attendance_records_marked_by ON attendance_records (marked_by);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON attendance_records
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();
