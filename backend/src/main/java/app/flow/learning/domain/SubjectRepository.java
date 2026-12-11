package app.flow.learning.domain;

import java.util.List;
import java.util.Optional;

/** Domain port for subjects. */
public interface SubjectRepository {

    <S extends Subject> S save(S subject);

    Optional<Subject> findById(Long id);

    /** Subjects ordered by name. */
    List<Subject> findPage(int page, int size);

    long count();

    boolean existsByName(String name);

    /** Same name taken by a different subject (used when renaming). */
    boolean existsByNameAndIdNot(String name, Long id);

    void delete(Subject subject);
}
