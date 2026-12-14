package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A file or link the teacher of a course shares with the group ("Материалы"), optionally tied to one lesson.
 *
 * <p>Immutable after creation: to change a material, delete it and add a new one. The author lives in identity and is
 * referenced by id (the DB checks the role); the lesson is kept as an id because the material never navigates to it.
 *
 * <p>Not mapped: {@code author_role} (constant from the DB default, used only by the role-checking FK).
 */
@Entity
@Table(name = "course_materials")
public class CourseMaterial {

    static final int TITLE_MAX_LENGTH = 200;
    static final int URL_MAX_LENGTH = 2000;
    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false, updatable = false)
    private CourseOffering course;

    @Column(name = "lesson_id", updatable = false)
    private Long lessonId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 10)
    private MaterialKind kind;

    @Column(name = "url", nullable = false, length = URL_MAX_LENGTH)
    private String url;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected CourseMaterial() {}

    /**
     * @param lesson optional lesson of the same course ({@code null} = material of the whole course)
     * @param authorId must be the teacher of the course
     */
    public CourseMaterial(
            CourseOffering course,
            Lesson lesson,
            Long authorId,
            String title,
            MaterialKind kind,
            String url,
            Instant createdAt) {
        this.course = Objects.requireNonNull(course, "course must not be null");
        if (authorId == null || !course.isTaughtBy(authorId)) {
            throw new IllegalArgumentException("Материал может добавить только преподаватель курса");
        }
        this.lessonId = lessonOf(course, lesson);
        this.authorId = authorId;
        this.title = requireText(title, "title", TITLE_MAX_LENGTH);
        this.kind = Objects.requireNonNull(kind, "kind must not be null");
        this.url = requireHttpUrl(url);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public boolean belongsTo(Long courseId) {
        return course.getId() != null && course.getId().equals(courseId);
    }

    public Long getId() {
        return id;
    }

    public CourseOffering getCourse() {
        return course;
    }

    public Long getLessonId() {
        return lessonId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getTitle() {
        return title;
    }

    public MaterialKind getKind() {
        return kind;
    }

    public String getUrl() {
        return url;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    // The database checks the same rule with the composite FK (lesson_id, course_id) -> lessons.
    private static Long lessonOf(CourseOffering course, Lesson lesson) {
        if (lesson == null) {
            return null;
        }
        if (!lesson.getCourse().equals(course)) {
            throw new IllegalArgumentException("Занятие " + lesson.getId() + " не относится к этому курсу");
        }
        return lesson.getId();
    }

    // Only absolute http(s) links: a "javascript:" or "file:" URL rendered as a link would be a security hole.
    private static String requireHttpUrl(String value) {
        String url = requireText(value, "url", URL_MAX_LENGTH);
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT)) || uri.getHost() == null) {
                throw new IllegalArgumentException("Ссылка должна начинаться с http:// или https://");
            }
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("Некорректная ссылка: " + url, ex);
        }
        return url;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CourseMaterial other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CourseMaterial.class.hashCode();
    }

    @Override
    public String toString() {
        return "CourseMaterial{id=" + id + ", kind=" + kind + ", title=" + title + "}";
    }
}
