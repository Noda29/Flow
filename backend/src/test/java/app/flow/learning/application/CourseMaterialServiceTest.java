package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.schedule.CourseAccessGuard;
import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseMaterialRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.MaterialKind;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.Subject;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CourseMaterialServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long COURSE = 10L;
    private static final long TEACHER = 3L;
    private static final String URL = "https://drive.example.com/a.pdf";

    private final CourseMaterialRepository materials = mock(CourseMaterialRepository.class);
    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final LessonRepository lessons = mock(LessonRepository.class);
    private final CourseAccessGuard access = mock(CourseAccessGuard.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final CourseMaterialService service =
            new CourseMaterialService(materials, courses, lessons, access, staff, Clock.fixed(NOW, ZoneOffset.UTC));

    private final CourseOffering course = withId(
            new CourseOffering(new StudyGroup("D-23-2", NOW), new Subject("Типографика", NOW), TEACHER, NOW), COURSE);
    private final UserView teacher = new UserView(TEACHER, "t@flow.kg", "Шамилова Аяна", Role.TEACHER, null);
    private final UserView student = new UserView(20L, "s@flow.kg", "Студент", Role.STUDENT, 7L);

    @BeforeEach
    void setUp() {
        when(courses.findById(COURSE)).thenReturn(Optional.of(course));
        when(staff.user(TEACHER)).thenReturn(teacher);
        when(staff.user(20L)).thenReturn(student);
        when(materials.save(any(CourseMaterial.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void should_listWithAuthorNames_when_viewerMayReadCourse() {
        CourseMaterial material = new CourseMaterial(course, null, TEACHER, "Слайды", MaterialKind.LINK, URL, NOW);
        when(materials.findByCourseId(COURSE)).thenReturn(List.of(material));
        when(staff.namesOf(Set.of(TEACHER))).thenReturn(Map.of(TEACHER, "Шамилова Аяна"));

        List<CourseMaterialView> views = service.list(20L, COURSE);

        verify(access).requireReader(student, course);
        assertThat(views).singleElement().satisfies(v -> {
            assertThat(v.title()).isEqualTo("Слайды");
            assertThat(v.authorName()).isEqualTo("Шамилова Аяна");
            assertThat(v.courseId()).isEqualTo(COURSE);
        });
    }

    @Test
    void should_notQueryNames_when_courseHasNoMaterials() {
        when(materials.findByCourseId(COURSE)).thenReturn(List.of());

        assertThat(service.list(20L, COURSE)).isEmpty();
        verify(staff, never()).namesOf(any());
    }

    @Test
    void should_return404BeforeAccessCheck_when_courseUnknown() {
        when(courses.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(20L, 99L)).isInstanceOf(NotFoundException.class);
        verify(access, never()).requireReader(any(), any());
    }

    @Test
    void should_propagate403_when_guardRefusesReader() {
        doThrow(new ForbiddenException("no")).when(access).requireReader(student, course);

        assertThatThrownBy(() -> service.list(20L, COURSE)).isInstanceOf(ForbiddenException.class);
        verify(materials, never()).findByCourseId(any());
    }

    @Test
    void should_createWithCurrentTimeAndAuthorName_when_teacherOfCourse() {
        CourseMaterialView view =
                service.create(TEACHER, COURSE, new CreateMaterialCommand("Лекция 1", MaterialKind.FILE, URL, null));

        verify(access).requireTeacher(TEACHER, course);
        assertThat(view.createdAt()).isEqualTo(NOW);
        assertThat(view.authorName()).isEqualTo("Шамилова Аяна");
        assertThat(view.lessonId()).isNull();
    }

    @Test
    void should_rejectWith400_when_lessonUnknown() {
        when(lessons.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(
                        TEACHER, COURSE, new CreateMaterialCommand("Лекция 1", MaterialKind.FILE, URL, 77L)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(materials, never()).save(any());
    }

    @Test
    void should_notSave_when_notTeacherOfCourse() {
        doThrow(new ForbiddenException("no")).when(access).requireTeacher(20L, course);

        assertThatThrownBy(() -> service.create(
                        20L, COURSE, new CreateMaterialCommand("Лекция 1", MaterialKind.FILE, URL, null)))
                .isInstanceOf(ForbiddenException.class);
        verify(materials, never()).save(any());
    }

    @Test
    void should_delete_when_materialBelongsToCourse() {
        CourseMaterial material = new CourseMaterial(course, null, TEACHER, "Слайды", MaterialKind.LINK, URL, NOW);
        when(materials.findById(5L)).thenReturn(Optional.of(material));

        service.delete(TEACHER, COURSE, 5L);

        verify(materials).delete(material);
    }

    @Test
    void should_return404_when_materialOfAnotherCourse() {
        CourseOffering other =
                withId(new CourseOffering(new StudyGroup("D-23-1", NOW), new Subject("UX-UI", NOW), TEACHER, NOW), 11L);
        when(materials.findById(5L))
                .thenReturn(
                        Optional.of(new CourseMaterial(other, null, TEACHER, "Чужое", MaterialKind.LINK, URL, NOW)));

        assertThatThrownBy(() -> service.delete(TEACHER, COURSE, 5L)).isInstanceOf(NotFoundException.class);
        verify(materials, never()).delete(any());
    }

    private static <T> T withId(T entity, long id) {
        try {
            Field field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
