-- More reasons to ring the bell: a grade was posted, a deadline is less than a day away, a direct message arrived,
-- somebody commented on the user's post. Repeated events must not flood the bell, and the database enforces that
-- with partial unique indexes; the application inserts these rows with INSERT ... ON CONFLICT DO NOTHING.

ALTER TABLE notifications
    DROP CONSTRAINT chk_notifications_type;
ALTER TABLE notifications
    ADD CONSTRAINT chk_notifications_type
        CHECK (type IN ('NEW_TASK', 'WORK_SUBMITTED', 'WORK_ACCEPTED', 'WORK_RETURNED', 'HIGH_RISK',
                        'TASK_GRADED', 'DEADLINE_SOON', 'NEW_MESSAGE', 'NEW_COMMENT'));

-- What a message or comment notification is about; it disappears with the chat or the post (like task_id).
ALTER TABLE notifications
    ADD COLUMN chat_id BIGINT REFERENCES chats (id) ON DELETE CASCADE,
    ADD COLUMN post_id BIGINT REFERENCES posts (id) ON DELETE CASCADE;

-- Each new type points at what it is about, and only message / comment notifications point at a chat / post.
ALTER TABLE notifications
    ADD CONSTRAINT chk_notifications_task_of_task_types
        CHECK (type NOT IN ('TASK_GRADED', 'DEADLINE_SOON') OR task_id IS NOT NULL),
    ADD CONSTRAINT chk_notifications_chat_only_for_messages
        CHECK ((type = 'NEW_MESSAGE') = (chat_id IS NOT NULL)),
    ADD CONSTRAINT chk_notifications_post_only_for_comments
        CHECK ((type = 'NEW_COMMENT') = (post_id IS NOT NULL));

-- One deadline reminder per student and task, ever: the reminder job runs every hour and sees the same deadline
-- many times while it is within 24 hours. This index is what makes the job idempotent.
CREATE UNIQUE INDEX ux_notifications_deadline_soon
    ON notifications (recipient_id, task_id) WHERE type = 'DEADLINE_SOON';

-- A busy chat or a popular post adds one unread line to the bell, not one per message or comment. Once the user
-- reads it, the row leaves the index and the next message may create a new one.
CREATE UNIQUE INDEX ux_notifications_unread_message
    ON notifications (recipient_id, chat_id) WHERE type = 'NEW_MESSAGE' AND read_at IS NULL;
CREATE UNIQUE INDEX ux_notifications_unread_comment
    ON notifications (recipient_id, post_id) WHERE type = 'NEW_COMMENT' AND read_at IS NULL;

-- Foreign keys are indexed (ON DELETE CASCADE from chats and posts looks rows up by them).
CREATE INDEX ix_notifications_chat_id ON notifications (chat_id) WHERE chat_id IS NOT NULL;
CREATE INDEX ix_notifications_post_id ON notifications (post_id) WHERE post_id IS NOT NULL;
