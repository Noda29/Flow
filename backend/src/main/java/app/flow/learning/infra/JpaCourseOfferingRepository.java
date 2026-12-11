package app.flow.learning.infra;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** List queries fetch group and subject in the same SQL query (JOIN FETCH), avoiding N+1 when mapping to DTOs. */
interface JpaCourseOfferingRepository extends JpaRepository<CourseOffering, Long>, CourseOfferingRepository {

    @Override
    default List<CourseOffering> findPage(int page, int size) {
        return queryPage(PageRequest.of(page, size));
    }

    @Query("select c from CourseOffering c join fetch c.group g join fetch c.subject s order by g.code, s.name")
    List<CourseOffering> queryPage(Pageable pageable);

    @Override
    @Query("select count(c) > 0 from CourseOffering c where c.group.id = :groupId and c.subject.id = :subjectId")
    boolean existsByGroupAndSubject(@Param("groupId") Long groupId, @Param("subjectId") Long subjectId);

    @Override
    @Query("select count(c) > 0 from CourseOffering c where c.group.id = :groupId")
    boolean existsByGroupId(@Param("groupId") Long groupId);

    @Override
    @Query("select count(c) > 0 from CourseOffering c where c.subject.id = :subjectId")
    boolean existsBySubjectId(@Param("subjectId") Long subjectId);

    @Override
    default List<CourseOffering> findByGroupIds(Collection<Long> groupIds) {
        return groupIds.isEmpty() ? List.of() : queryByGroupIds(groupIds);
    }

    @Query("""
            select c from CourseOffering c join fetch c.group g join fetch c.subject s
            where g.id in :groupIds
            order by g.code, s.name
            """)
    List<CourseOffering> queryByGroupIds(@Param("groupIds") Collection<Long> groupIds);

    @Override
    default List<CourseOffering> findByIds(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queryByIds(ids);
    }

    @Query("select c from CourseOffering c join fetch c.group join fetch c.subject where c.id in :ids order by c.id")
    List<CourseOffering> queryByIds(@Param("ids") Collection<Long> ids);

    @Override
    @Query("""
            select c from CourseOffering c join fetch c.group g join fetch c.subject s
            where c.teacherId = :teacherId
            order by g.code, s.name
            """)
    List<CourseOffering> findByTeacherId(@Param("teacherId") Long teacherId);
}
