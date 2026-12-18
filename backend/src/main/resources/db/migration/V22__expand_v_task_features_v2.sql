-- v_task_features v2: 15 ML features instead of 10. The first 10 columns keep their meaning and order (V7); five new
-- features are appended after past_score_ratio, and missed_deadline stays the last column.
--
-- CREATE OR REPLACE VIEW can only append columns after the existing ones (it would put the new features after
-- missed_deadline), so the view is dropped and created again. Nothing in the database depends on it: Java reads it
-- with plain SELECTs (JdbcRiskFeatureSource, JdbcProgressQueries), so DROP without CASCADE is safe and fails loudly if
-- that ever changes.
--
-- SINGLE SOURCE OF TRUTH FOR ML FEATURES. Keep in sync with RiskFeatures.NAMES (Java) and ml/features.json, and
-- refresh ml/golden/golden.json together with the model.
--
-- New features (all double precision). "Cutoff" = least(b.deadline, now()): a training row whose deadline has passed
-- only sees what was known at its deadline, an open row sees everything up to now. No feature looks past the cutoff.
--   attendance_rate_30d      (PRESENT + LATE) / (all marks - EXCUSED) for lessons in the 30 days before the cutoff;
--                            1 without marks (or only EXCUSED ones)
--   recent_absent_count      ABSENT marks for lessons in the 14 days before the cutoff (0 without marks)
--   rework_count             SUBMITTED -> IN_PROGRESS transitions of this assignment up to the cutoff (the teacher
--                            sent the work back)
--   lessons_until_deadline   lessons of the student's group starting in [now(), deadline]; 0 once the deadline passed
--   course_past_score_ratio  mean score / max_score of the student's earlier scored work in THIS course; falls back to
--                            past_score_ratio (and so to 1 without any history), personal tasks have no course
DROP VIEW v_task_features;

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
         SELECT a.id                         AS assignment_id,
                a.task_id,
                a.student_id,
                u.group_id,
                a.status,
                a.score,
                t.kind,
                t.course_offering_id,
                t.max_score,
                t.weight,
                t.created_at,
                t.deadline,
                least(t.deadline, now())     AS cutoff,
                acc.done_at,
                lc.changed_at                AS status_changed_at,
                CASE
                    WHEN acc.done_at IS NOT NULL THEN (acc.done_at > t.deadline)::int
                    WHEN now() > t.deadline THEN 1
                    END                      AS missed
         FROM task_assignments a
                  JOIN tasks t ON t.id = a.task_id
                  JOIN users u ON u.id = a.student_id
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
       coalesce(hist.late_ratio, 0)::double precision                                     AS past_late_ratio,
       coalesce(hist.score_ratio, 1)::double precision                                    AS past_score_ratio,
       coalesce(att.attendance_rate, 1)::double precision                                 AS attendance_rate_30d,
       coalesce(att.absent_count, 0)::double precision                                    AS recent_absent_count,
       (SELECT count(*)
        FROM task_status_history h
        WHERE h.assignment_id = b.assignment_id
          AND h.from_status = 'SUBMITTED'
          AND h.to_status = 'IN_PROGRESS'
          AND h.changed_at <= b.cutoff)::double precision                                 AS rework_count,
       (SELECT count(*)
        FROM lessons l
        WHERE l.group_id = b.group_id
          AND l.starts_at >= now()
          AND l.starts_at <= b.deadline)::double precision                                AS lessons_until_deadline,
       coalesce(course_hist.score_ratio, hist.score_ratio, 1)::double precision           AS course_past_score_ratio,
       b.missed                                                                           AS missed_deadline
FROM base b
         -- The student's earlier assignments: deadline already passed and before this row's deadline.
         LEFT JOIN LATERAL (
    SELECT avg(o.missed)                                                    AS late_ratio,
           avg(o.score / o.max_score) FILTER (WHERE o.score IS NOT NULL)    AS score_ratio
    FROM base o
    WHERE o.student_id = b.student_id
      AND o.assignment_id <> b.assignment_id
      AND o.deadline < b.cutoff) hist ON TRUE
         -- The same, limited to this course (NULL for personal tasks: they have no course).
         LEFT JOIN LATERAL (
    SELECT avg(o.score / o.max_score) AS score_ratio
    FROM base o
    WHERE o.student_id = b.student_id
      AND o.assignment_id <> b.assignment_id
      AND o.course_offering_id = b.course_offering_id
      AND o.score IS NOT NULL
      AND o.deadline < b.cutoff) course_hist ON TRUE
         -- Attendance marks of lessons that started before the cutoff.
         LEFT JOIN LATERAL (
    SELECT (count(*) FILTER (WHERE r.status IN ('PRESENT', 'LATE')))::double precision
               / nullif(count(*) FILTER (WHERE r.status <> 'EXCUSED'), 0)              AS attendance_rate,
           count(*) FILTER (WHERE r.status = 'ABSENT'
               AND l.starts_at >= b.cutoff - INTERVAL '14 days')                       AS absent_count
    FROM attendance_records r
             JOIN lessons l ON l.id = r.lesson_id
    WHERE r.student_id = b.student_id
      AND l.starts_at >= b.cutoff - INTERVAL '30 days'
      AND l.starts_at < b.cutoff) att ON TRUE;
