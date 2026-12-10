package app.flow.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TeacherTest extends UserContractTest<Teacher> {

    @Override
    protected Teacher create(String email, String passwordHash, String fullName, Instant createdAt) {
        return new Teacher(email, passwordHash, fullName, "Кафедра ИТ", createdAt);
    }

    @Override
    protected Role expectedRole() {
        return Role.TEACHER;
    }

    @Test
    void should_keepDepartment_when_created() {
        assertThat(valid().getDepartment()).isEqualTo("Кафедра ИТ");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void should_rejectCreation_when_departmentIsBlank(String department) {
        assertThatThrownBy(() -> new Teacher("ivan@flow.kg", HASH, "Иван Петров", department, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("department");
    }

    @Test
    void should_rejectCreation_when_departmentLongerThanColumn() {
        String department = "x".repeat(Teacher.DEPARTMENT_MAX_LENGTH + 1);

        assertThatThrownBy(() -> new Teacher("ivan@flow.kg", HASH, "Иван Петров", department, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_changeDepartment_when_moved() {
        Teacher teacher = valid();

        teacher.moveToDepartment(" Кафедра математики ");

        assertThat(teacher.getDepartment()).isEqualTo("Кафедра математики");
    }

    @Test
    void should_keepOldDepartment_when_moveTargetIsNull() {
        Teacher teacher = valid();

        assertThatThrownBy(() -> teacher.moveToDepartment(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(teacher.getDepartment()).isEqualTo("Кафедра ИТ");
    }
}
