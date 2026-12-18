-- Calendar export (.ics): a lesson needs its room (LOCATION) and topic (DESCRIPTION). CREATE OR REPLACE VIEW may only
-- append columns, so both go last; they are NULL for task deadlines and events.
CREATE OR REPLACE VIEW v_calendar_items AS
SELECT 'LESSON'        AS item_type,
       l.id            AS source_id,
       s.name          AS title,
       l.lesson_type   AS subtype,
       l.starts_at,
       l.ends_at,
       l.group_id,
       l.teacher_id,
       NULL::bigint    AS student_id,
       NULL::bigint    AS author_id,
       NULL::varchar(1000) AS description,
       r.code          AS location,
       l.topic         AS topic
FROM lessons l
         JOIN course_offerings c ON c.id = l.course_offering_id
         JOIN subjects s ON s.id = c.subject_id
         JOIN rooms r ON r.id = l.room_id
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
       t.author_id,
       NULL::varchar(1000) AS description,
       NULL::varchar(20)   AS location,
       NULL::varchar(200)  AS topic
FROM tasks t
         JOIN task_assignments a ON a.task_id = t.id
WHERE t.deadline IS NOT NULL
UNION ALL
SELECT 'EVENT'         AS item_type,
       e.id            AS source_id,
       e.title,
       e.scope::varchar(20) AS subtype,
       e.starts_at,
       e.ends_at,
       e.group_id,
       NULL::bigint    AS teacher_id,
       NULL::bigint    AS student_id,
       e.owner_id      AS author_id,
       e.description,
       NULL::varchar(20)   AS location,
       NULL::varchar(200)  AS topic
FROM calendar_events e;
