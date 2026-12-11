-- Grading: maximum score and weight of reviewed tasks, the score of an accepted assignment, and the grading method a
-- course uses to turn scores into a final result (Strategy: SIMPLE, WEIGHTED, BEST_N).

-- ---------------------------------------------------------------------------------------------------------------
-- max_score NULL means "reviewed but not graded" (e.g. a plain homework check). Personal tasks are never graded and
-- have no weight. Existing reviewed tasks get the default weight 1 before the constraint is added.
ALTER TABLE tasks
    ADD COLUMN max_score NUMERIC(6, 2),
    ADD COLUMN weight    NUMERIC(6, 2);

UPDATE tasks
SET weight = 1
WHERE kind <> 'PERSONAL';

ALTER TABLE tasks
    ADD CONSTRAINT chk_tasks_max_score_positive
        CHECK (max_score IS NULL OR max_score > 0),
    ADD CONSTRAINT chk_tasks_weight_positive
        CHECK (weight IS NULL OR weight > 0),
    ADD CONSTRAINT chk_tasks_grading_only_for_reviewed
        CHECK ((kind = 'PERSONAL') = (weight IS NULL) AND (kind <> 'PERSONAL' OR max_score IS NULL));

-- ---------------------------------------------------------------------------------------------------------------
-- A score is given to accepted work only. "score <= tasks.max_score" spans two tables and is checked in Java.
ALTER TABLE task_assignments
    ADD COLUMN score NUMERIC(6, 2),
    ADD CONSTRAINT chk_task_assignments_score_non_negative
        CHECK (score IS NULL OR score >= 0),
    ADD CONSTRAINT chk_task_assignments_score_only_when_done
        CHECK (score IS NULL OR status = 'DONE');

-- ---------------------------------------------------------------------------------------------------------------
-- Owned by the tasks module (1:1 extension of course_offerings), so learning does not need to know about grading.
-- A course without a row uses WEIGHTED.
CREATE TABLE course_grading_policies
(
    course_offering_id BIGINT PRIMARY KEY REFERENCES course_offerings (id) ON DELETE CASCADE,
    method             VARCHAR(20) NOT NULL,
    best_n             INTEGER,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_course_grading_policies_method
        CHECK (method IN ('SIMPLE', 'WEIGHTED', 'BEST_N')),
    -- N is given exactly when the method needs it.
    CONSTRAINT chk_course_grading_policies_best_n
        CHECK ((method = 'BEST_N') = (best_n IS NOT NULL) AND (best_n IS NULL OR best_n > 0))
);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON course_grading_policies
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();
