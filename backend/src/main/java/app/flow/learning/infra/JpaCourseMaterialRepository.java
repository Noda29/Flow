package app.flow.learning.infra;

import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseMaterialRepository;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Served by the index {@code ix_course_materials_course_created (course_id, created_at DESC, id DESC)}. */
interface JpaCourseMaterialRepository extends JpaRepository<CourseMaterial, Long>, CourseMaterialRepository {

    @Override
    @Query("select m from CourseMaterial m where m.course.id = :courseId order by m.createdAt desc, m.id desc")
    List<CourseMaterial> findByCourseId(@Param("courseId") Long courseId);
}
