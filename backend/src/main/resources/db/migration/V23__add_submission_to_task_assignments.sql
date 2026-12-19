-- What the student hands in with «Сдать на проверку»: a link to the work (repository, document, drive folder) and a
-- short comment for the reviewer. Both are optional and belong to the student's own copy of the task. Sending the work
-- back keeps the last submission, so the reviewer still sees what was handed in; submitting again replaces it.
ALTER TABLE task_assignments
    ADD COLUMN submission_link    VARCHAR(500),
    ADD COLUMN submission_comment VARCHAR(1000),
    -- Only web links: the reviewer opens it in a browser, so no javascript: or file: schemes.
    ADD CONSTRAINT chk_task_assignments_submission_link
        CHECK (submission_link IS NULL OR submission_link ~* '^https?://[^[:space:]]+$'),
    ADD CONSTRAINT chk_task_assignments_submission_comment_not_blank
        CHECK (submission_comment IS NULL OR btrim(submission_comment) <> '');
