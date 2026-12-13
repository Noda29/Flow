-- Course materials ("Материалы" tab): links to files or pages a teacher attaches to a course, optionally to a lesson.
-- No binary upload: FILE and LINK both store a URL (e.g. a shared drive link); the kind only tells the UI which icon
-- to show.

-- The composite FK to lessons (id, course_offering_id) reuses uq_lessons_id_course created in V5 for tasks.
CREATE TABLE course_materials
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    course_id   BIGINT        NOT NULL REFERENCES course_offerings (id) ON DELETE CASCADE,
    lesson_id   BIGINT,
    author_id   BIGINT        NOT NULL,
    author_role VARCHAR(20)   NOT NULL DEFAULT 'TEACHER',
    title       VARCHAR(200)  NOT NULL,
    kind        VARCHAR(10)   NOT NULL,
    url         VARCHAR(2000) NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_course_materials_kind
        CHECK (kind IN ('FILE', 'LINK')),
    CONSTRAINT chk_course_materials_title_not_blank
        CHECK (btrim(title) <> ''),
    CONSTRAINT chk_course_materials_url_http
        CHECK (url ~* '^https?://'),
    -- Only teachers author materials; the composite FK checks the user's role.
    CONSTRAINT chk_course_materials_author_role
        CHECK (author_role = 'TEACHER'),
    CONSTRAINT fk_course_materials_author
        FOREIGN KEY (author_id, author_role) REFERENCES users (id, role) ON DELETE RESTRICT,
    -- The lesson must be a lesson of the same course. Deleting the lesson keeps the material and clears only
    -- lesson_id (column list in SET NULL, PostgreSQL 15+); course_id stays untouched.
    CONSTRAINT fk_course_materials_lesson
        FOREIGN KEY (lesson_id, course_id) REFERENCES lessons (id, course_offering_id) ON DELETE SET NULL (lesson_id)
);

CREATE INDEX ix_course_materials_course_created ON course_materials (course_id, created_at DESC, id DESC);
CREATE INDEX ix_course_materials_author_id ON course_materials (author_id);
CREATE INDEX ix_course_materials_lesson_id ON course_materials (lesson_id);
