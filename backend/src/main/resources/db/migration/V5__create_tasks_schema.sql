-- Tasks schema: tasks (SINGLE_TABLE by kind), task_assignments (status per student), task_status_history,
-- and the status trigger that mirrors app.flow.tasks.domain.TaskStatus.

-- ---------------------------------------------------------------------------------------------------------------
-- A graded lesson (lab, exam) is linked to a teacher task; the composite FK below keeps the lesson inside the same
-- course as the task. It needs (id, course_offering_id) to be unique on lessons.
ALTER TABLE lessons
    ADD CONSTRAINT uq_lessons_id_course UNIQUE (id, course_offering_id);

-- ---------------------------------------------------------------------------------------------------------------
-- kind is the JPA discriminator: PERSONAL (a student's own task), TEACHER (from a teacher to students of a course),
-- GROUP (team work of several students, set by a teacher).
CREATE TABLE tasks
(
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind               VARCHAR(20)  NOT NULL,
    title              VARCHAR(200) NOT NULL,
    description        VARCHAR(4000),
    author_id          BIGINT       NOT NULL,
    -- Role the author must have, derived from kind; checked by the composite FK to users (id, role).
    author_role        VARCHAR(20)  NOT NULL
        GENERATED ALWAYS AS (CASE WHEN kind = 'PERSONAL' THEN 'STUDENT' ELSE 'TEACHER' END) STORED,
    course_offering_id BIGINT REFERENCES course_offerings (id) ON DELETE RESTRICT,
    lesson_id          BIGINT,
    deadline           TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_tasks_kind
        CHECK (kind IN ('PERSONAL', 'TEACHER', 'GROUP')),
    CONSTRAINT chk_tasks_title_not_blank
        CHECK (btrim(title) <> ''),
    -- Tasks from a teacher always belong to a course and have a deadline; a personal task may have neither.
    CONSTRAINT chk_tasks_course_required
        CHECK (kind = 'PERSONAL' OR course_offering_id IS NOT NULL),
    CONSTRAINT chk_tasks_deadline_required
        CHECK (kind = 'PERSONAL' OR deadline IS NOT NULL),
    -- Only a teacher task can grade a lesson.
    CONSTRAINT chk_tasks_lesson_only_for_teacher_task
        CHECK (lesson_id IS NULL OR kind = 'TEACHER'),
    CONSTRAINT fk_tasks_author
        FOREIGN KEY (author_id, author_role) REFERENCES users (id, role) ON DELETE RESTRICT,
    CONSTRAINT fk_tasks_lesson
        FOREIGN KEY (lesson_id, course_offering_id) REFERENCES lessons (id, course_offering_id) ON DELETE RESTRICT
);

CREATE INDEX ix_tasks_author_id ON tasks (author_id);
CREATE INDEX ix_tasks_course_offering_id ON tasks (course_offering_id);
CREATE INDEX ix_tasks_lesson_id ON tasks (lesson_id);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON tasks
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------------------------
-- One row per (task, student). The status lives here, for every kind of task, so one trigger, one history and one
-- ML feature row ("a student facing a deadline") work the same way everywhere.
CREATE TABLE task_assignments
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id      BIGINT      NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    student_id   BIGINT      NOT NULL,
    student_role VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
    status       VARCHAR(20) NOT NULL DEFAULT 'TODO',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_task_assignments_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'SUBMITTED', 'DONE')),
    CONSTRAINT chk_task_assignments_student_role
        CHECK (student_role = 'STUDENT'),
    CONSTRAINT fk_task_assignments_student
        FOREIGN KEY (student_id, student_role) REFERENCES users (id, role) ON DELETE CASCADE,
    CONSTRAINT uq_task_assignments_task_student UNIQUE (task_id, student_id)
);

-- "My tasks" of a student, filtered by status.
CREATE INDEX ix_task_assignments_student_status ON task_assignments (student_id, status);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON task_assignments
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------------------------------------------
-- Every status an assignment has had, written only by the trigger. from_status is NULL for the initial TODO.
CREATE TABLE task_status_history
(
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assignment_id BIGINT      NOT NULL REFERENCES task_assignments (id) ON DELETE CASCADE,
    from_status   VARCHAR(20),
    to_status     VARCHAR(20) NOT NULL,
    changed_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_task_status_history_assignment ON task_status_history (assignment_id, changed_at);

-- ---------------------------------------------------------------------------------------------------------------
-- The transition matrix. MUST match TaskStatus.canTransitionTo; TaskStatusTransitionIT compares them pair by pair.
CREATE FUNCTION task_status_transition_allowed(from_status VARCHAR, to_status VARCHAR, review_required BOOLEAN)
    RETURNS BOOLEAN
    LANGUAGE sql
    IMMUTABLE AS
$$
SELECT CASE from_status
           WHEN 'TODO' THEN to_status = 'IN_PROGRESS'
           WHEN 'IN_PROGRESS' THEN to_status = CASE WHEN review_required THEN 'SUBMITTED' ELSE 'DONE' END
           WHEN 'SUBMITTED' THEN review_required AND to_status IN ('DONE', 'IN_PROGRESS')
           ELSE FALSE
           END;
$$;

-- Which kinds are reviewed by a teacher. MUST match Task.requiresReview() in the subtypes.
CREATE FUNCTION task_kind_requires_review(task_kind VARCHAR)
    RETURNS BOOLEAN
    LANGUAGE sql
    IMMUTABLE AS
$$
SELECT task_kind <> 'PERSONAL';
$$;

CREATE FUNCTION check_task_status_transition() RETURNS trigger
    LANGUAGE plpgsql AS
$$
DECLARE
    review BOOLEAN;
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.status <> 'TODO' THEN
            RAISE EXCEPTION 'task assignment must start in TODO, got %', NEW.status
                USING ERRCODE = 'check_violation', CONSTRAINT = 'chk_task_assignments_transition';
        END IF;
        RETURN NEW;
    END IF;

    IF NEW.status IS DISTINCT FROM OLD.status THEN
        SELECT task_kind_requires_review(t.kind) INTO review FROM tasks t WHERE t.id = NEW.task_id;
        IF NOT task_status_transition_allowed(OLD.status, NEW.status, review) THEN
            RAISE EXCEPTION 'illegal task status transition % -> %', OLD.status, NEW.status
                USING ERRCODE = 'check_violation', CONSTRAINT = 'chk_task_assignments_transition';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_task_assignments_check_status
    BEFORE INSERT OR UPDATE OF status
    ON task_assignments
    FOR EACH ROW
EXECUTE FUNCTION check_task_status_transition();

CREATE FUNCTION record_task_status_history() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'INSERT' THEN
        INSERT INTO task_status_history (assignment_id, from_status, to_status) VALUES (NEW.id, NULL, NEW.status);
    ELSIF NEW.status IS DISTINCT FROM OLD.status THEN
        INSERT INTO task_status_history (assignment_id, from_status, to_status) VALUES (NEW.id, OLD.status, NEW.status);
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_task_assignments_status_history
    AFTER INSERT OR UPDATE OF status
    ON task_assignments
    FOR EACH ROW
EXECUTE FUNCTION record_task_status_history();
