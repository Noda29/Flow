package app.flow.learning.application.schedule;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.shared.error.ForbiddenException;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Course access with the real role policies: course 10 is taught by teacher 3 to group 7 (curated by curator 30);
 * group 8 is foreign.
 */
class CourseAccessGuardTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final StudyGroupRepository groups = mock(StudyGroupRepository.class);
    private final CourseAccessGuard guard = new CourseAccessGuard(List.of(
            new StudentSchedulePolicy(),
            new TeacherSchedulePolicy(),
            new CuratorSchedulePolicy(groups),
            new AdminSchedulePolicy()));

    private final StudyGroup group7 = withId(new StudyGroup("D-23-2", NOW), 7L);
    private final CourseOffering course =
            withId(new CourseOffering(group7, new Subject("Типографика", NOW), 3L, NOW), 10L);

    CourseAccessGuardTest() {
        when(groups.findByCuratorId(30L)).thenReturn(List.of(group7));
        when(groups.findByCuratorId(31L)).thenReturn(List.of(withId(new StudyGroup("D-23-1", NOW), 8L)));
    }

    @ParameterizedTest(name = "{0} id={1} group={2} -> allowed={3}")
    @CsvSource({
        "STUDENT, 20, 7,    true",
        "STUDENT, 21, 8,    false",
        "TEACHER, 3,  ,     true",
        "TEACHER, 4,  ,     false",
        "CURATOR, 30, ,     true",
        "CURATOR, 31, ,     false",
        "ADMIN,   1,  ,     true"
    })
    void should_allowOnlyViewersOfCourse_when_readingContent(Role role, long id, Long groupId, boolean allowed) {
        UserView viewer = new UserView(id, "u@flow.kg", "Пользователь", role, groupId);

        if (allowed) {
            assertThatCode(() -> guard.requireReader(viewer, course)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> guard.requireReader(viewer, course)).isInstanceOf(ForbiddenException.class);
        }
    }

    @ParameterizedTest(name = "{0} id={1} group={2} -> allowed={3}")
    @CsvSource({
        "STUDENT, 20, 7,    false",
        "STUDENT, 21, 8,    false",
        "TEACHER, 3,  ,     true",
        "TEACHER, 4,  ,     false",
        "CURATOR, 30, ,     true",
        "CURATOR, 31, ,     false",
        "ADMIN,   1,  ,     true"
    })
    void should_allowOnlyStaffOfCourse_when_readingGroupRecords(Role role, long id, Long groupId, boolean allowed) {
        UserView viewer = new UserView(id, "u@flow.kg", "Пользователь", role, groupId);

        if (allowed) {
            assertThatCode(() -> guard.requireGroupRecordsReader(viewer, course))
                    .doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> guard.requireGroupRecordsReader(viewer, course))
                    .isInstanceOf(ForbiddenException.class);
        }
    }

    @Test
    void should_allowChange_when_teacherOfCourse() {
        assertThatCode(() -> guard.requireTeacher(3L, course)).doesNotThrowAnyException();
    }

    @Test
    void should_forbidChange_when_anyoneElse() {
        assertThatThrownBy(() -> guard.requireTeacher(4L, course)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> guard.requireTeacher(1L, course)).isInstanceOf(ForbiddenException.class);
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
