package app.flow.learning.infra;

import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaStudyGroupRepository extends JpaRepository<StudyGroup, Long>, StudyGroupRepository {

    @Override
    default List<StudyGroup> findPage(int page, int size) {
        return findAll(PageRequest.of(page, size, Sort.by("code"))).getContent();
    }

    @Override
    boolean existsByCode(String code);

    @Override
    boolean existsByCodeAndIdNot(String code, Long id);

    @Override
    @Query("select g from StudyGroup g where g.curatorId = :curatorId order by g.code")
    List<StudyGroup> findByCuratorId(@Param("curatorId") Long curatorId);
}
