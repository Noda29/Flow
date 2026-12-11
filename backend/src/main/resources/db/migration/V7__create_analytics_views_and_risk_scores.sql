-- Read models for analytics, the assistant and ML:
--   v_task_features  - one row per assignment with a deadline: risk features + the training label
--   v_calendar_items - lessons and task deadlines in one timeline (calendar events join when that module appears)
--   task_risk_scores - last risk estimate per assignment, written by the assistant

-- ---------------------------------------------------------------------------------------------------------------
-- SINGLE SOURCE OF TRUTH FOR ML FEATURES. Both ml/train.py and the Java inference read this view. The feature
-- columns, their ORDER and meaning are a contract with the ML team: keep them in sync with
-- RiskFeatures.NAMES in Java and ml/features.json, and refresh the golden file when anything changes.
--
-- Features (all double precision, the model takes a float tensor):
--   days_given        deadline - task creation, in days
--   hours_left        deadline - now(), in hours (negative = overdue)
--   status_rank       TODO 0, IN_PROGRESS 1, SUBMITTED 2, DONE 3
--   hours_in_status   hours since the last status change
--   is_group          1 for team work
--   is_graded         1 if the task has a maximum score
--   weight            task weight (1 for personal tasks)
--   parallel_load     the student's other open assignments due within +-3 days of this deadline
--   past_late_ratio   share of the student's earlier assignments that missed their deadline (0 without history)
--   past_score_ratio  mean score / max_score of the student's earlier scored work (1 without history)
-- "Earlier" = other assignments whose deadline already passed and lies before this row's deadline, so a training
-- row never sees its own future.
--
-- Label: missed_deadline = 1 if the work was not accepted (DONE) by the deadline, 0 if it was, NULL while the
-- deadline has not passed and the work is not done.
CREATE VIEW v_task_features AS
WITH accepted AS (
    SELECT assignment_id, min(changed_at) AS done_at
    FROM task_status_history
    WHERE to_status = 'DONE'
    GROUP BY assignment_id),
     last_change AS (
         SELECT assignment_id, max(changed_at) AS changed_at
         FROM task_status_history
         GROUP BY assignment_id),
     base AS (
         SELECT a.id          AS assignment_id,
                a.task_id,
                a.student_id,
                a.status,
                a.score,
                t.kind,
                t.max_score,
                t.weight,
                t.created_at,
                t.deadline,
                acc.done_at,
                lc.changed_at AS status_changed_at,
                CASE
                    WHEN acc.done_at IS NOT NULL THEN (acc.done_at > t.deadline)::int
                    WHEN now() > t.deadline THEN 1
                    END       AS missed
         FROM task_assignments a
                  JOIN tasks t ON t.id = a.task_id
                  LEFT JOIN accepted acc ON acc.assignment_id = a.id
                  LEFT JOIN last_change lc ON lc.assignment_id = a.id
         WHERE t.deadline IS NOT NULL)
SELECT b.assignment_id,
       b.task_id,
       b.student_id,
       b.deadline,
       (extract(EPOCH FROM b.deadline - b.created_at) / 86400.0)::double precision        AS days_given,
       (extract(EPOCH FROM b.deadline - now()) / 3600.0)::double precision                AS hours_left,
       (CASE b.status
            WHEN 'TODO' THEN 0
            WHEN 'IN_PROGRESS' THEN 1
            WHEN 'SUBMITTED' THEN 2
            ELSE 3 END)::double precision                                                  AS status_rank,
       (extract(EPOCH FROM now() - b.status_changed_at) / 3600.0)::double precision       AS hours_in_status,
       (b.kind = 'GROUP')::int::double precision                                          AS is_group,
       (b.max_score IS NOT NULL)::int::double precision                                   AS is_graded,
       coalesce(b.weight, 1)::double precision                                            AS weight,
       (SELECT count(*)
        FROM base o
        WHERE o.student_id = b.student_id
          AND o.assignment_id <> b.assignment_id
          AND o.status <> 'DONE'
          AND o.deadline BETWEEN b.deadline - INTERVAL '3 days' AND b.deadline + INTERVAL '3 days'
       )::double precision                                                                AS parallel_load,
       coalesce((SELECT avg(o.missed)
                 FROM base o
                 WHERE o.student_id = b.student_id
                   AND o.assignment_id <> b.assignment_id
                   AND o.deadline < least(b.deadline, now())), 0)::double precision       AS past_late_ratio,
       coalesce((SELECT avg(o.score / o.max_score)
                 FROM base o
                 WHERE o.student_id = b.student_id
                   AND o.assignment_id <> b.assignment_id
                   AND o.score IS NOT NULL
                   AND o.deadline < least(b.deadline, now())), 1)::double precision       AS past_score_ratio,
       b.missed                                                                           AS missed_deadline
FROM base b;

-- ---------------------------------------------------------------------------------------------------------------
-- One timeline for the calendar and the dashboard. Who sees a row:
--   LESSON        students of group_id and the teacher (teacher_id)
--   TASK_DEADLINE the assigned student (student_id) and the task author (author_id); one row per assignment
-- Calendar events will be added with the calendar module (new migration, CREATE OR REPLACE VIEW).
CREATE VIEW v_calendar_items AS
SELECT 'LESSON'        AS item_type,
       l.id            AS source_id,
       s.name          AS title,
       l.lesson_type   AS subtype,
       l.starts_at,
       l.ends_at,
       l.group_id,
       l.teacher_id,
       NULL::bigint    AS student_id,
       NULL::bigint    AS author_id
FROM lessons l
         JOIN course_offerings c ON c.id = l.course_offering_id
         JOIN subjects s ON s.id = c.subject_id
UNION ALL
SELECT 'TASK_DEADLINE' AS item_type,
       t.id            AS source_id,
       t.title,
       t.kind          AS subtype,
       t.deadline      AS starts_at,
       t.deadline      AS ends_at,
       NULL::bigint    AS group_id,
       NULL::bigint    AS teacher_id,
       a.student_id,
       t.author_id
FROM tasks t
         JOIN task_assignments a ON a.task_id = t.id
WHERE t.deadline IS NOT NULL;

-- ---------------------------------------------------------------------------------------------------------------
-- Last risk estimate per assignment (owned by the assistant module). Recomputed after status changes; the scorer
-- column says whether the ONNX model or the rule-based fallback produced it.
CREATE TABLE task_risk_scores
(
    assignment_id BIGINT PRIMARY KEY REFERENCES task_assignments (id) ON DELETE CASCADE,
    probability   NUMERIC(5, 4) NOT NULL,
    level         VARCHAR(10)   NOT NULL,
    scorer        VARCHAR(20)   NOT NULL,
    scored_at     TIMESTAMPTZ   NOT NULL,

    CONSTRAINT chk_task_risk_scores_probability CHECK (probability BETWEEN 0 AND 1),
    CONSTRAINT chk_task_risk_scores_level CHECK (level IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT chk_task_risk_scores_scorer CHECK (scorer IN ('RULE_BASED', 'ONNX'))
);

-- "Which of my tasks are at high risk?" filters by level.
CREATE INDEX ix_task_risk_scores_level ON task_risk_scores (level);

-- Calendar range queries over deadlines (lessons are served by their GiST/EXCLUDE indexes).
CREATE INDEX ix_tasks_deadline ON tasks (deadline) WHERE deadline IS NOT NULL;
