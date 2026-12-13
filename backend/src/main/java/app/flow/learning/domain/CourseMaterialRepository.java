package app.flow.learning.domain;

import java.util.List;
import java.util.Optional;

/** Domain port for course materials; implemented by Spring Data in {@code learning.infra}. */
public interface CourseMaterialRepository {

    <M extends CourseMaterial> M save(M material);

    Optional<CourseMaterial> findById(Long id);

    /** Materials of one course, newest first. */
    List<CourseMaterial> findByCourseId(Long courseId);

    void delete(CourseMaterial material);
}
