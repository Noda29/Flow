package app.flow.learning.infra;

import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Lesson queries use {@code uq_attendance_records_lesson_student (lesson_id, student_id)}, student queries
 * {@code ix_attendance_records_student_id}. The student history fetches lesson, course and subject in the same query,
 * because every history row shows them.
 */
interface JpaAttendanceRepository extends JpaRepository<AttendanceRecord, Long>, AttendanceRepository {

    @Override
    @Query("select a from AttendanceRecord a where a.lesson.id = :lessonId")
    List<AttendanceRecord> findByLessonId(@Param("lessonId") Long lessonId);

    @Override
    @Query("select a from AttendanceRecord a where a.lesson.course.id = :courseId")
    List<AttendanceRecord> findByCourseId(@Param("courseId") Long courseId);

    @Override
    @Query("""
            select a from AttendanceRecord a
            join fetch a.lesson l join fetch l.course c join fetch c.subject
            where a.studentId = :studentId
            order by l.startsAt desc, a.id desc
            """)
    List<AttendanceRecord> findByStudentId(@Param("studentId") Long studentId);

    @Override
    @Query("select a from AttendanceRecord a where a.studentId in :studentIds")
    List<AttendanceRecord> findByStudentIdIn(@Param("studentIds") Collection<Long> studentIds);
}
