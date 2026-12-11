-- A course with lessons must not disappear silently: before this migration deleting a course also deleted its whole
-- timetable (ON DELETE CASCADE). Now the database refuses, and the admin removes the lessons explicitly first.
-- ON UPDATE CASCADE stays: a teacher change on the course still moves to all of its lessons.
ALTER TABLE lessons
    DROP CONSTRAINT fk_lessons_course_offering,
    ADD CONSTRAINT fk_lessons_course_offering
        FOREIGN KEY (course_offering_id, group_id, teacher_id)
            REFERENCES course_offerings (id, group_id, teacher_id)
            ON UPDATE CASCADE ON DELETE RESTRICT;
