-- Community (Lite): one chat per study group and direct 1:1 chats, text messages only, polled by the client.
-- Group chat members are not stored: they are derived from the group (students, curator, teachers of its courses),
-- so a transferred student moves to the new group's chat without any bookkeeping.
CREATE TABLE chats
(
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind           VARCHAR(10) NOT NULL,
    study_group_id BIGINT REFERENCES study_groups (id) ON DELETE CASCADE,
    -- Direct chat participants as an ordered pair, so (a, b) and (b, a) are the same chat.
    user_low       BIGINT REFERENCES users (id) ON DELETE CASCADE,
    user_high      BIGINT REFERENCES users (id) ON DELETE CASCADE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chk_chats_kind CHECK (kind IN ('GROUP', 'DIRECT')),
    CONSTRAINT chk_chats_group_shape
        CHECK ((kind = 'GROUP') = (study_group_id IS NOT NULL)),
    CONSTRAINT chk_chats_direct_shape
        CHECK ((kind = 'DIRECT') = (user_low IS NOT NULL AND user_high IS NOT NULL)
            AND (user_low IS NULL OR user_low < user_high)),
    CONSTRAINT uq_chats_study_group UNIQUE (study_group_id),
    CONSTRAINT uq_chats_direct_pair UNIQUE (user_low, user_high)
);

CREATE INDEX ix_chats_user_high ON chats (user_high);

CREATE TABLE chat_messages
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_id    BIGINT        NOT NULL REFERENCES chats (id) ON DELETE CASCADE,
    author_id  BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_chat_messages_body_not_blank CHECK (btrim(body) <> '')
);

-- Polling "messages after id N" and "last message per chat".
CREATE INDEX ix_chat_messages_chat_id ON chat_messages (chat_id, id);
CREATE INDEX ix_chat_messages_author_id ON chat_messages (author_id);
