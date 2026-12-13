package app.flow.learning.domain;

import static app.flow.learning.domain.TestIds.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CourseMaterialTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long TEACHER = 3L;
    private static final String URL = "https://drive.example.com/typography.pdf";

    private final CourseOffering course = withId(
            new CourseOffering(new StudyGroup("D-23-2", NOW), new Subject("Типографика", NOW), TEACHER, NOW), 10L);
    private final CourseOffering otherCourse =
            withId(new CourseOffering(new StudyGroup("D-23-1", NOW), new Subject("UX-UI", NOW), TEACHER, NOW), 11L);
    private final Room room = new Room("209", 30, NOW);

    @Test
    void should_keepAllFields_when_createdForWholeCourse() {
        CourseMaterial material =
                new CourseMaterial(course, null, TEACHER, "  Лекция 1  ", MaterialKind.FILE, URL, NOW);

        assertThat(material.getCourse()).isSameAs(course);
        assertThat(material.getLessonId()).isNull();
        assertThat(material.getAuthorId()).isEqualTo(TEACHER);
        assertThat(material.getTitle()).isEqualTo("Лекция 1");
        assertThat(material.getKind()).isEqualTo(MaterialKind.FILE);
        assertThat(material.getUrl()).isEqualTo(URL);
        assertThat(material.getCreatedAt()).isEqualTo(NOW);
        assertThat(material.belongsTo(10L)).isTrue();
        assertThat(material.belongsTo(11L)).isFalse();
    }

    @Test
    void should_rememberLesson_when_lessonOfSameCourse() {
        Lesson lesson = withId(lecture(course), 55L);

        CourseMaterial material = new CourseMaterial(course, lesson, TEACHER, "Слайды", MaterialKind.LINK, URL, NOW);

        assertThat(material.getLessonId()).isEqualTo(55L);
    }

    @Test
    void should_reject_when_lessonOfAnotherCourse() {
        Lesson foreign = withId(lecture(otherCourse), 56L);

        assertThatThrownBy(() -> new CourseMaterial(course, foreign, TEACHER, "Слайды", MaterialKind.LINK, URL, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("не относится к этому курсу");
    }

    @Test
    void should_reject_when_authorIsNotCourseTeacher() {
        assertThatThrownBy(() -> new CourseMaterial(course, null, 99L, "Слайды", MaterialKind.LINK, URL, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("преподаватель курса");
    }

    @Test
    void should_reject_when_authorMissing() {
        assertThatThrownBy(() -> new CourseMaterial(course, null, null, "Слайды", MaterialKind.LINK, URL, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("преподаватель курса");
    }

    @Test
    void should_belongToNoCourse_when_courseNotSavedYet() {
        CourseOffering unsaved =
                new CourseOffering(new StudyGroup("D-23-3", NOW), new Subject("Типографика", NOW), TEACHER, NOW);

        CourseMaterial material = new CourseMaterial(unsaved, null, TEACHER, "Слайды", MaterialKind.LINK, URL, NOW);

        assertThat(material.belongsTo(10L)).isFalse();
    }

    @Test
    void should_acceptUrl_when_schemeInUpperCase() {
        String url = "HTTPS://Drive.Example.com/typography.pdf";

        CourseMaterial material = new CourseMaterial(course, null, TEACHER, "Слайды", MaterialKind.FILE, url, NOW);

        assertThat(material.getUrl()).isEqualTo(url);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "javascript:alert(1)",
                "file:///etc/passwd",
                "ftp://host/file",
                "drive.example.com/x",
                "https://",
                "http:/no-host/file.pdf",
                "https://bad host/x"
            })
    void should_reject_when_urlIsNotAbsoluteHttp(String url) {
        assertThatThrownBy(() -> new CourseMaterial(course, null, TEACHER, "Слайды", MaterialKind.LINK, url, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_titleBlankOrKindMissing() {
        assertThatThrownBy(() -> new CourseMaterial(course, null, TEACHER, " ", MaterialKind.LINK, URL, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CourseMaterial(course, null, TEACHER, "Слайды", null, URL, NOW))
                .isInstanceOf(NullPointerException.class);
    }

    private Lesson lecture(CourseOffering of) {
        return new Lecture(of, room, NOW, NOW.plusSeconds(3600), null, NOW);
    }
}
