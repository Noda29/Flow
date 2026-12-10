package app.flow.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class StudentTest extends UserContractTest<Student> {

    @Override
    protected Student create(String email, String passwordHash, String fullName, Instant createdAt) {
        return new Student(email, passwordHash, fullName, 7L, createdAt);
    }

    @Override
    protected Role expectedRole() {
        return Role.STUDENT;
    }

    @Test
    void should_keepGroup_when_created() {
        assertThat(valid().getGroupId()).isEqualTo(7L);
    }

    @Test
    void should_rejectCreation_when_groupIsNull() {
        assertThatThrownBy(() -> new Student("ivan@flow.kg", HASH, "Иван Петров", null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("group");
    }

    @Test
    void should_changeGroup_when_transferred() {
        Student student = valid();

        student.transferTo(9L);

        assertThat(student.getGroupId()).isEqualTo(9L);
    }

    @Test
    void should_keepOldGroup_when_transferTargetIsNull() {
        Student student = valid();

        assertThatThrownBy(() -> student.transferTo(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(student.getGroupId()).isEqualTo(7L);
    }
}
