-- Identity schema: users (SINGLE_TABLE inheritance by role) and minimal study_groups.

-- Generic trigger function: keeps updated_at current on every UPDATE.
-- Reused by every table that has an updated_at column.
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

-- Study group (e.g. D-23-2). Owned by the learning module; created here because users.group_id references it.
CREATE TABLE study_groups
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_study_groups_code UNIQUE (code)
);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON study_groups
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- All user types live in one table; "role" is the JPA discriminator (STUDENT, TEACHER, CURATOR, ADMIN).
-- Subtype-specific columns are nullable; their presence per role is enforced by CHECK constraints.
CREATE TABLE users
(
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    role          VARCHAR(20)  NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(200) NOT NULL,
    group_id      BIGINT REFERENCES study_groups (id) ON DELETE RESTRICT,
    department    VARCHAR(150),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_users_role
        CHECK (role IN ('STUDENT', 'TEACHER', 'CURATOR', 'ADMIN')),
    CONSTRAINT chk_users_email_not_blank
        CHECK (btrim(email) <> ''),
    CONSTRAINT chk_users_full_name_not_blank
        CHECK (btrim(full_name) <> ''),
    -- A student always belongs to a group; nobody else has group_id.
    CONSTRAINT chk_users_student_group
        CHECK ((role = 'STUDENT') = (group_id IS NOT NULL)),
    -- A teacher always has a department; only teachers and curators may have one.
    CONSTRAINT chk_users_teacher_department
        CHECK (role <> 'TEACHER' OR department IS NOT NULL),
    CONSTRAINT chk_users_department_owner
        CHECK (department IS NULL OR role IN ('TEACHER', 'CURATOR'))
);

-- Case-insensitive unique login.
CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));
-- FK index: lists of students by group.
CREATE INDEX ix_users_group_id ON users (group_id);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON users
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();
