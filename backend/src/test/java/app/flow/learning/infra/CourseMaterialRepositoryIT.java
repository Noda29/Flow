package app.flow.learning.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseMaterialRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.MaterialKind;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Mapping of {@link CourseMaterial} and the V13 constraints that protect the table from code that skips Java. */
@IntegrationTest
@Transactional
class CourseMaterialRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant LESSON_START = Instant.parse("2026-05-20T04:00:00Z");
    private static final String URL = "https://drive.example.com/a.pdf";

    private final CourseMaterialRepository materials;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final UserRepository users;
    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private long teacher;
    private long curator;
    private CourseOffering typography;
    private CourseOffering ux;
    private Lesson typographyLesson;
    private Lesson uxLesson;

    @Autowired
    CourseMaterialRepositoryIT(
            CourseMaterialRepository materials,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            UserRepository users,
            EntityManager entityManager,
            JdbcClient jdbc) {
        this.materials = materials;
        this.courses = courses;
        this.lessons = lessons;
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.users = users;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        StudyGroup group = groups.save(new StudyGroup("D-23-2", NOW));
        teacher = users.save(new Teacher("t@flow.kg", "$2a$10$x", "Шамилова Аяна", "Дизайн", NOW))
                .getId();
        curator = users.save(new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, NOW))
                .getId();
        Room room = rooms.save(new Room("209", 30, NOW));
        typography =
                courses.save(new CourseOffering(group, subjects.save(new Subject("Типографика", NOW)), teacher, NOW));
        ux = courses.save(new CourseOffering(group, subjects.save(new Subject("UX-UI", NOW)), teacher, NOW));
        typographyLesson = lessons.saveAndFlush(
                new Lecture(typography, room, LESSON_START, LESSON_START.plus(Duration.ofHours(1)), null, NOW));
        uxLesson = lessons.saveAndFlush(new Lecture(
                ux, room, LESSON_START.plus(Duration.ofHours(2)), LESSON_START.plus(Duration.ofHours(3)), null, NOW));
    }

    @Test
    void should_returnCourseMaterialsNewestFirst_when_listedByCourse() {
        materials.save(material(typography, null, "Старое", NOW));
        materials.save(material(typography, typographyLesson, "Новое", NOW.plusSeconds(60)));
        materials.save(material(ux, null, "Чужое", NOW.plusSeconds(120)));
        flushAndClear();

        assertThat(materials.findByCourseId(typography.getId()))
                .extracting(CourseMaterial::getTitle, CourseMaterial::getLessonId)
                .containsExactly(tuple("Новое", typographyLesson.getId()), tuple("Старое", null));
    }

    @Test
    void should_keepMaterialWithoutLesson_when_lessonDeleted() {
        CourseMaterial saved = materials.save(material(typography, typographyLesson, "Слайды", NOW));
        flushAndClear();

        jdbc.sql("delete from lessons where id = :id")
                .param("id", typographyLesson.getId())
                .update();
        entityManager.clear();

        CourseMaterial reloaded = materials.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getLessonId()).isNull();
        assertThat(reloaded.belongsTo(typography.getId())).isTrue();
    }

    @Test
    void should_rejectMaterial_when_lessonBelongsToAnotherCourse() {
        assertThatThrownBy(() -> insert(typography.getId(), uxLesson.getId(), teacher, "LINK", URL))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_course_materials_lesson");
    }

    @Test
    void should_rejectMaterial_when_authorIsNotATeacher() {
        assertThatThrownBy(() -> insert(typography.getId(), null, curator, "LINK", URL))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_course_materials_author");
    }

    @Test
    void should_rejectMaterial_when_kindUnknown() {
        assertThatThrownBy(() -> insert(typography.getId(), null, teacher, "VIDEO", URL))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_course_materials_kind");
    }

    @Test
    void should_rejectMaterial_when_urlIsNotHttp() {
        assertThatThrownBy(() -> insert(typography.getId(), null, teacher, "LINK", "javascript:alert(1)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_course_materials_url_http");
    }

    @Test
    void should_deleteMaterials_when_courseDeleted() {
        materials.save(material(ux, null, "Слайды", NOW));
        flushAndClear();
        jdbc.sql("delete from lessons where course_offering_id = :id")
                .param("id", ux.getId())
                .update();

        jdbc.sql("delete from course_offerings where id = :id")
                .param("id", ux.getId())
                .update();

        assertThat(materials.findByCourseId(ux.getId())).isEmpty();
    }

    private CourseMaterial material(CourseOffering course, Lesson lesson, String title, Instant createdAt) {
        return new CourseMaterial(course, lesson, teacher, title, MaterialKind.LINK, URL, createdAt);
    }

    private void insert(long courseId, Long lessonId, long authorId, String kind, String url) {
        jdbc.sql("""
                        insert into course_materials (course_id, lesson_id, author_id, title, kind, url)
                        values (:course, :lesson, :author, 'Слайды', :kind, :url)
                        """)
                .param("course", courseId)
                .param("lesson", lessonId)
                .param("author", authorId)
                .param("kind", kind)
                .param("url", url)
                .update();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
