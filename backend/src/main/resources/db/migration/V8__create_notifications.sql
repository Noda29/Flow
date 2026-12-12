-- In-app notifications («колокольчик»). Created by the notification module from domain events after commit;
-- the client polls the unread count (no WebSocket).
CREATE TABLE notifications
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient_id BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type         VARCHAR(30)  NOT NULL,
    title        VARCHAR(200) NOT NULL,
    body         VARCHAR(500),
    -- What the notification is about; it disappears with the task.
    task_id      BIGINT REFERENCES tasks (id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at      TIMESTAMPTZ,

    CONSTRAINT chk_notifications_type
        CHECK (type IN ('NEW_TASK', 'WORK_SUBMITTED', 'WORK_ACCEPTED', 'WORK_RETURNED', 'HIGH_RISK')),
    CONSTRAINT chk_notifications_title_not_blank CHECK (btrim(title) <> ''),
    CONSTRAINT chk_notifications_read_after_created CHECK (read_at IS NULL OR read_at >= created_at)
);

-- The list, newest first.
CREATE INDEX ix_notifications_recipient_created ON notifications (recipient_id, created_at DESC, id DESC);
-- The bell asks for the unread count all the time: a small partial index answers it.
CREATE INDEX ix_notifications_recipient_unread ON notifications (recipient_id) WHERE read_at IS NULL;
CREATE INDEX ix_notifications_task_id ON notifications (task_id);
