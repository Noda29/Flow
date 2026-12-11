-- Personal notes (Lite). Full-text-ish search by substring uses a trigram index.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE notes
(
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id           BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title              VARCHAR(200) NOT NULL,
    content            VARCHAR(20000),
    -- A note may be about a course; it survives the course (the link is just cleared).
    course_offering_id BIGINT REFERENCES course_offerings (id) ON DELETE SET NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_notes_title_not_blank CHECK (btrim(title) <> '')
);

-- "My notes", recently edited first.
CREATE INDEX ix_notes_owner_updated ON notes (owner_id, updated_at DESC);
CREATE INDEX ix_notes_course_offering_id ON notes (course_offering_id);
-- ILIKE '%text%' over title and content: a B-tree cannot help with a leading wildcard, a trigram GIN index can.
CREATE INDEX ix_notes_search_trgm ON notes USING gin ((title || ' ' || coalesce(content, '')) gin_trgm_ops);

CREATE TRIGGER trg_set_updated_at
    BEFORE UPDATE
    ON notes
    FOR EACH ROW
EXECUTE FUNCTION set_updated_at();
