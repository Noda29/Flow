package app.flow.learning.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Domain port for lessons. Period queries return lessons overlapping {@code [from, to)} ordered by start time, with
 * course, subject, group and room loaded in the same query.
 */
public interface LessonRepository {

    /**
     * Saves and flushes immediately, so a broken EXCLUDE constraint (double booking) surfaces inside the calling
     * service instead of at commit time.
     */
    <L extends Lesson> L saveAndFlush(L lesson);

    Optional<Lesson> findById(Long id);

    void delete(Lesson lesson);

    boolean existsByRoomId(Long roomId);

    boolean existsByCourseId(Long courseId);

    List<Lesson> findForGroupsInPeriod(Collection<Long> groupIds, Instant from, Instant to);

    List<Lesson> findForTeacherInPeriod(Long teacherId, Instant from, Instant to);

    /** Lessons of one course that have started by {@code now} (attendance can be marked), the latest first. */
    List<Lesson> findStartedForCourse(Long courseId, Instant now);
}
