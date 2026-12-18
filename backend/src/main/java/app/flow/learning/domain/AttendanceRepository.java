package app.flow.learning.domain;

import java.util.Collection;
import java.util.List;

/** Domain port for attendance marks; implemented by Spring Data in {@code learning.infra}. */
public interface AttendanceRepository {

    /**
     * Saves and flushes at once, so a broken {@code UNIQUE (lesson_id, student_id)} (two parallel first marks of the
     * same student) surfaces inside the calling service as a conflict instead of at commit time.
     */
    <R extends AttendanceRecord> List<R> saveAllAndFlush(Iterable<R> records);

    /** All marks of one lesson (served by the unique index, leading column {@code lesson_id}). */
    List<AttendanceRecord> findByLessonId(Long lessonId);

    /** All marks of all lessons of one course. */
    List<AttendanceRecord> findByCourseId(Long courseId);

    /** Marks of one student with lesson, course and subject loaded; the latest lesson first. */
    List<AttendanceRecord> findByStudentId(Long studentId);

    /** Marks of several students in one query (lessons are not loaded); for per-student summaries of a group. */
    List<AttendanceRecord> findByStudentIdIn(Collection<Long> studentIds);
}
