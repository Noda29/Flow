-- Feed (Lite): text posts, likes and follows (no video, polls or reposts).
CREATE TABLE posts
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    author_id  BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       VARCHAR(5000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_posts_body_not_blank CHECK (btrim(body) <> '')
);

CREATE INDEX ix_posts_author_created ON posts (author_id, created_at DESC);
CREATE INDEX ix_posts_created ON posts (created_at DESC, id DESC);

-- A like per (post, user): the primary key makes liking twice impossible.
CREATE TABLE post_likes
(
    post_id    BIGINT      NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
);

CREATE INDEX ix_post_likes_user_id ON post_likes (user_id);

CREATE TABLE follows
(
    follower_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    author_id   BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (follower_id, author_id),
    CONSTRAINT chk_follows_not_self CHECK (follower_id <> author_id)
);

CREATE INDEX ix_follows_author_id ON follows (author_id);
