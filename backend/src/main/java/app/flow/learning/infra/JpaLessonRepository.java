package app.flow.learning.infra;

import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Period queries use the same half-open overlap rule as the database: {@code startsAt < to AND endsAt > from}.
 * Course, subject, group and room are fetched in the same query, because every schedule card shows them.
 */
interface JpaLessonRepository extends JpaRepository<Lesson, Long>, LessonRepository {

    @Override
    @Query("select count(l) > 0 from Lesson l where l.room.id = :roomId")
    boolean existsByRoomId(@Param("roomId") Long roomId);

    @Override
    @Query("select count(l) > 0 from Lesson l where l.course.id = :courseId")
    boolean existsByCourseId(@Param("courseId") Long courseId);

    @Override
    default List<Lesson> findForGroupsInPeriod(Collection<Long> groupIds, Instant from, Instant to) {
        return groupIds.isEmpty() ? List.of() : queryForGroupsInPeriod(groupIds, from, to);
    }

    @Query("""
            select l from Lesson l
            join fetch l.course c join fetch c.subject join fetch c.group join fetch l.room
            where l.groupId in :groupIds and l.startsAt < :to and l.endsAt > :from
            order by l.startsAt, l.id
            """)
    List<Lesson> queryForGroupsInPeriod(
            @Param("groupIds") Collection<Long> groupIds, @Param("from") Instant from, @Param("to") Instant to);

    @Override
    @Query("""
            select l from Lesson l
            join fetch l.course c join fetch c.subject join fetch c.group join fetch l.room
            where l.teacherId = :teacherId and l.startsAt < :to and l.endsAt > :from
            order by l.startsAt, l.id
            """)
    List<Lesson> findForTeacherInPeriod(
            @Param("teacherId") Long teacherId, @Param("from") Instant from, @Param("to") Instant to);

    @Override
    @Query("""
            select l from Lesson l
            join fetch l.course c join fetch c.subject join fetch c.group join fetch l.room
            where c.id = :courseId and l.startsAt <= :now
            order by l.startsAt desc, l.id desc
            """)
    List<Lesson> findStartedForCourse(@Param("courseId") Long courseId, @Param("now") Instant now);
}
