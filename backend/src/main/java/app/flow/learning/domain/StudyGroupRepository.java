package app.flow.learning.domain;

import java.util.List;
import java.util.Optional;

/** Domain port for study groups; implemented by Spring Data in {@code learning.infra}. */
public interface StudyGroupRepository {

    <G extends StudyGroup> G save(G group);

    Optional<StudyGroup> findById(Long id);

    List<StudyGroup> findAllById(Iterable<Long> ids);

    /** Groups ordered by code. */
    List<StudyGroup> findPage(int page, int size);

    long count();

    boolean existsById(Long id);

    boolean existsByCode(String code);

    /** Same code taken by a different group (used when renaming). */
    boolean existsByCodeAndIdNot(String code, Long id);

    void delete(StudyGroup group);

    List<StudyGroup> findByCuratorId(Long curatorId);

    /** Every group (there are a few dozen at most). */
    List<StudyGroup> findAll();
}
