-- Feed (Lite): flat comments under posts. Comments are immutable, so no updated_at.
CREATE TABLE post_comments
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    post_id    BIGINT        NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    author_id  BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_post_comments_body_not_blank CHECK (btrim(body) <> '')
);

CREATE INDEX ix_post_comments_post_created ON post_comments (post_id, created_at, id);
CREATE INDEX ix_post_comments_author_id ON post_comments (author_id);
