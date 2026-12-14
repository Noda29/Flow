-- Notes: pinning and tags (Lite). A tag is a short normalized label; 0..5 per note (limit enforced in the domain).
ALTER TABLE notes
    ADD COLUMN pinned BOOLEAN NOT NULL DEFAULT FALSE;

-- "My notes": pinned first, then recently edited.
CREATE INDEX ix_notes_owner_pinned_updated ON notes (owner_id, pinned DESC, updated_at DESC);

CREATE TABLE note_tags
(
    note_id BIGINT      NOT NULL REFERENCES notes (id) ON DELETE CASCADE,
    tag     VARCHAR(30) NOT NULL,

    PRIMARY KEY (note_id, tag),
    CONSTRAINT chk_note_tags_normalized CHECK (tag = lower(btrim(tag)) AND tag <> '')
);

-- Filter "notes with tag X"; the primary key covers lookups by note.
CREATE INDEX ix_note_tags_tag ON note_tags (tag, note_id);
