-- Per-user "read up to" marker of a chat, for unread counters. Chat members are derived (group, curator, teachers),
-- so the marker is keyed by (chat, user), not by a membership row. Messages of other authors with an id above the
-- marker are unread.
CREATE TABLE chat_read_markers
(
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_id              BIGINT      NOT NULL REFERENCES chats (id) ON DELETE CASCADE,
    user_id              BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    last_read_message_id BIGINT      NOT NULL DEFAULT 0,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uq_chat_read_markers_chat_user UNIQUE (chat_id, user_id),
    CONSTRAINT chk_chat_read_markers_id_not_negative CHECK (last_read_message_id >= 0)
);

CREATE INDEX ix_chat_read_markers_user_id ON chat_read_markers (user_id);

-- Backfill: every current member (group students, curator and course teachers; both sides of a direct chat) starts
-- with the existing history read, so old chats do not show up as fully unread. A user without a marker (a chat or
-- membership created later) has read nothing yet.
INSERT INTO chat_read_markers (chat_id, user_id, last_read_message_id)
SELECT c.id, member.user_id, COALESCE((SELECT max(m.id) FROM chat_messages m WHERE m.chat_id = c.id), 0)
FROM chats c
         JOIN LATERAL (
    SELECT u.id AS user_id FROM users u WHERE c.kind = 'GROUP' AND u.group_id = c.study_group_id
    UNION
    SELECT g.curator_id FROM study_groups g WHERE c.kind = 'GROUP' AND g.id = c.study_group_id AND g.curator_id IS NOT NULL
    UNION
    SELECT o.teacher_id FROM course_offerings o WHERE c.kind = 'GROUP' AND o.group_id = c.study_group_id
    UNION
    SELECT c.user_low WHERE c.kind = 'DIRECT'
    UNION
    SELECT c.user_high WHERE c.kind = 'DIRECT'
    ) member ON TRUE
ON CONFLICT DO NOTHING;
