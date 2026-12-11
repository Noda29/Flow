package app.flow.learning.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Domain port for course offerings. List methods load group and subject eagerly (one query, no N+1). */
public interface CourseOfferingRepository {

    <C extends CourseOffering> C save(C course);

    /** Flushes at once: a teacher change cascades to lessons and may break the teacher EXCLUDE constraint. */
    <C extends CourseOffering> C saveAndFlush(C course);

    Optional<CourseOffering> findById(Long id);

    /** Courses ordered by group code, then subject name. */
    List<CourseOffering> findPage(int page, int size);

    long count();

    boolean existsByGroupAndSubject(Long groupId, Long subjectId);

    boolean existsByGroupId(Long groupId);

    boolean existsBySubjectId(Long subjectId);

    void delete(CourseOffering course);

    List<CourseOffering> findByGroupIds(Collection<Long> groupIds);

    List<CourseOffering> findByIds(Collection<Long> ids);

    List<CourseOffering> findByTeacherId(Long teacherId);
}
