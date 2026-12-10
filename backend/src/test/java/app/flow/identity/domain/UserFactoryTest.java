package app.flow.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class UserFactoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final UserFactory factory = new UserFactory();

    @ParameterizedTest
    @EnumSource(Role.class)
    void should_createSubtypeWithRequestedRole_when_roleRegistered(Role role) {
        User user = factory.create(role, validDraftFor(role));

        assertThat(user.role()).isEqualTo(role);
    }

    @Test
    void should_createStudentInGroup_when_roleStudent() {
        User user = factory.create(Role.STUDENT, draft(7L, null));

        assertThat(user)
                .isInstanceOfSatisfying(
                        Student.class, s -> assertThat(s.getGroupId()).isEqualTo(7L));
    }

    @Test
    void should_createTeacherWithDepartment_when_roleTeacher() {
        User user = factory.create(Role.TEACHER, draft(null, "Кафедра ИТ"));

        assertThat(user)
                .isInstanceOfSatisfying(
                        Teacher.class, t -> assertThat(t.getDepartment()).isEqualTo("Кафедра ИТ"));
    }

    @Test
    void should_rejectGroup_when_roleIsNotStudent() {
        assertThatThrownBy(() -> factory.create(Role.TEACHER, draft(7L, "Кафедра ИТ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("groupId");
    }

    @Test
    void should_rejectDepartment_when_roleStudent() {
        assertThatThrownBy(() -> factory.create(Role.STUDENT, draft(7L, "Кафедра ИТ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("department");
    }

    @Test
    void should_rejectDepartment_when_roleAdmin() {
        assertThatThrownBy(() -> factory.create(Role.ADMIN, draft(null, "Кафедра ИТ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("department");
    }

    @Test
    void should_delegateInvariantsToSubtype_when_studentHasNoGroup() {
        assertThatThrownBy(() -> factory.create(Role.STUDENT, draft(null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("group");
    }

    private static UserDraft validDraftFor(Role role) {
        return switch (role) {
            case STUDENT -> draft(7L, null);
            case TEACHER -> draft(null, "Кафедра ИТ");
            case CURATOR, ADMIN -> draft(null, null);
        };
    }

    private static UserDraft draft(Long groupId, String department) {
        return new UserDraft("u@flow.kg", "$2a$10$x", "Пользователь", groupId, department, NOW);
    }
}
