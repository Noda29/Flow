package app.flow.learning.application;

import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.MaterialKind;
import java.time.Instant;

/** A course material with the author's name (from identity) for the "Материалы" tab. */
public record CourseMaterialView(
        Long id,
        Long courseId,
        Long lessonId,
        String title,
        MaterialKind kind,
        String url,
        Long authorId,
        String authorName,
        Instant createdAt) {

    public static CourseMaterialView of(CourseMaterial material, Long courseId, String authorName) {
        return new CourseMaterialView(
                material.getId(),
                courseId,
                material.getLessonId(),
                material.getTitle(),
                material.getKind(),
                material.getUrl(),
                material.getAuthorId(),
                authorName,
                material.getCreatedAt());
    }
}
