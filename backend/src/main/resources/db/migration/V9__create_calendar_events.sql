-- Calendar events (Lite): personal, for a study group, or for the whole college. Lessons and task deadlines already
-- come from their own tables through v_calendar_items; events join that view here.
CREATE TABLE calendar_events
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    scope       VARCHAR(10)   NOT NULL,
    title       VARCHAR(200)  NOT NULL,
    description VARCHAR(1000),
    starts_at   TIMESTAMPTZ   NOT NULL,
    ends_at     TIMESTAMPTZ   NOT NULL,
    owner_id    BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    group_id    BIGINT REFERENCES study_groups (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_calendar_events_scope CHECK (scope IN ('PERSONAL', 'GROUP', 'COLLEGE')),
    CONSTRAINT chk_calendar_events_title_not_blank CHECK (btrim(title) <> ''),
    CONSTRAINT chk_calendar_events_time_order CHECK (ends_at >= starts_at),
    -- Exactly group events name a group.
    CONSTRAINT chk_calendar_events_group CHECK ((scope = 'GROUP') = (group_id IS NOT NULL))
);

CREATE INDEX ix_calendar_events_starts_at ON calendar_events (starts_at);
CREATE INDEX ix_calendar_events_owner_id ON calendar_events (owner_id);
CREATE INDEX ix_calendar_events_group_id ON calendar_events (group_id);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON calendar_events
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

-- Same columns as in V7 (CREATE OR REPLACE VIEW may only append), plus EVENT rows:
--   EVENT  subtype = scope; author_id = owner; group_id for GROUP events; COLLEGE events are for everybody.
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
WHERE t.deadline IS NOT NULL
UNION ALL
SELECT 'EVENT'         AS item_type,
       e.id            AS source_id,
       e.title,
       -- REPLACE VIEW cannot change a column type: keep subtype varchar(20) as in V7.
       e.scope::varchar(20) AS subtype,
       e.starts_at,
       e.ends_at,
       e.group_id,
       NULL::bigint    AS teacher_id,
       NULL::bigint    AS student_id,
       e.owner_id      AS author_id
FROM calendar_events e;
