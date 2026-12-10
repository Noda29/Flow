-- Learning schema: subjects, rooms, course offerings, lessons (SINGLE_TABLE by lesson_type), group curators.

-- Lets a GiST index combine "=" on bigint with "&&" on ranges (needed by EXCLUDE below).
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------------------------------------------------
-- Role-checked references.
-- A CHECK cannot look into another table, so "teacher_id must point to a TEACHER" is enforced with a composite FK
-- to users(id, role): the referencing table stores a constant role column that must match the user's role.
-- ---------------------------------------------------------------------------------------------------------------
ALTER TABLE users
    ADD CONSTRAINT uq_users_id_role UNIQUE (id, role);

-- Curator of a study group (optional). Deleting the curator only clears the link.
ALTER TABLE study_groups
    ADD COLUMN curator_id   BIGINT,
    ADD COLUMN curator_role VARCHAR(20) NOT NULL DEFAULT 'CURATOR',
    ADD CONSTRAINT chk_study_groups_curator_role CHECK (curator_role = 'CURATOR'),
    ADD CONSTRAINT fk_study_groups_curator
        FOREIGN KEY (curator_id, curator_role) REFERENCES users (id, role)
            ON DELETE SET NULL (curator_id);

CREATE INDEX ix_study_groups_curator_id ON study_groups (curator_id);

-- ---------------------------------------------------------------------------------------------------------------
CREATE TABLE subjects
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       VARCHAR(150) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_subjects_name UNIQUE (name),
    CONSTRAINT chk_subjects_name_not_blank CHECK (btrim(name) <> '')
);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON subjects
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------------------------
CREATE TABLE rooms
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(20) NOT NULL,
    capacity   INTEGER,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_rooms_code UNIQUE (code),
    CONSTRAINT chk_rooms_code_not_blank CHECK (btrim(code) <> ''),
    CONSTRAINT chk_rooms_capacity_positive CHECK (capacity IS NULL OR capacity > 0)
);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON rooms
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------------------------
-- A subject taught to a group by a teacher (e.g. "UX-UI for D-23-2 by Daniyarov").
CREATE TABLE course_offerings
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id     BIGINT      NOT NULL REFERENCES study_groups (id) ON DELETE RESTRICT,
    subject_id   BIGINT      NOT NULL REFERENCES subjects (id) ON DELETE RESTRICT,
    teacher_id   BIGINT      NOT NULL,
    teacher_role VARCHAR(20) NOT NULL DEFAULT 'TEACHER',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_course_offerings_teacher_role CHECK (teacher_role = 'TEACHER'),
    CONSTRAINT fk_course_offerings_teacher
        FOREIGN KEY (teacher_id, teacher_role) REFERENCES users (id, role) ON DELETE RESTRICT,
    -- A group studies a subject once.
    CONSTRAINT uq_course_offerings_group_subject UNIQUE (group_id, subject_id),
    -- Target of the composite FK from lessons.
    CONSTRAINT uq_course_offerings_id_group_teacher UNIQUE (id, group_id, teacher_id)
);

CREATE INDEX ix_course_offerings_subject_id ON course_offerings (subject_id);
CREATE INDEX ix_course_offerings_teacher_id ON course_offerings (teacher_id);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON course_offerings
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------------------------
-- One row per concrete lesson. lesson_type is the JPA discriminator (LECTURE, PRACTICE, LAB_WORK, EXAM).
--
-- group_id and teacher_id are deliberate copies from course_offerings: EXCLUDE can only use columns of its own
-- table. The composite FK keeps the copies equal to the course (ON UPDATE CASCADE follows a teacher change), so the
-- redundancy cannot drift.
CREATE TABLE lessons
(
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lesson_type        VARCHAR(20)  NOT NULL,
    course_offering_id BIGINT       NOT NULL,
    group_id           BIGINT       NOT NULL,
    teacher_id         BIGINT       NOT NULL,
    room_id            BIGINT       NOT NULL REFERENCES rooms (id) ON DELETE RESTRICT,
    starts_at          TIMESTAMPTZ  NOT NULL,
    ends_at            TIMESTAMPTZ  NOT NULL,
    -- Half-open [start, end): a lesson ending at 12:00 does not clash with one starting at 12:00.
    period             TSTZRANGE    NOT NULL GENERATED ALWAYS AS (tstzrange(starts_at, ends_at, '[)')) STORED,
    topic              VARCHAR(200),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_lessons_type
        CHECK (lesson_type IN ('LECTURE', 'PRACTICE', 'LAB_WORK', 'EXAM')),
    CONSTRAINT chk_lessons_time_order
        CHECK (ends_at > starts_at),
    CONSTRAINT fk_lessons_course_offering
        FOREIGN KEY (course_offering_id, group_id, teacher_id)
            REFERENCES course_offerings (id, group_id, teacher_id)
            ON UPDATE CASCADE ON DELETE CASCADE,

    -- Nobody and nothing can be in two places at once.
    CONSTRAINT ex_lessons_room_overlap
        EXCLUDE USING gist (room_id WITH =, period WITH &&),
    CONSTRAINT ex_lessons_group_overlap
        EXCLUDE USING gist (group_id WITH =, period WITH &&),
    CONSTRAINT ex_lessons_teacher_overlap
        EXCLUDE USING gist (teacher_id WITH =, period WITH &&)
);

-- The GiST indexes behind the EXCLUDE constraints also serve schedule queries by group/teacher/room and period.
CREATE INDEX ix_lessons_course_offering_id ON lessons (course_offering_id);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON lessons
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();
