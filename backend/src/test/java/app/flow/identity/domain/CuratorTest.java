package app.flow.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CuratorTest extends UserContractTest<Curator> {

    @Override
    protected Curator create(String email, String passwordHash, String fullName, Instant createdAt) {
        return new Curator(email, passwordHash, fullName, null, createdAt);
    }

    @Override
    protected Role expectedRole() {
        return Role.CURATOR;
    }

    @Test
    void should_allowNoDepartment_when_created() {
        assertThat(valid().getDepartment()).isNull();
    }

    @Test
    void should_keepDepartment_when_given() {
        Curator curator = new Curator("ivan@flow.kg", HASH, "Иван Петров", "Кафедра ИТ", NOW);

        assertThat(curator.getDepartment()).isEqualTo("Кафедра ИТ");
    }

    @Test
    void should_rejectCreation_when_departmentIsBlankButNotNull() {
        assertThatThrownBy(() -> new Curator("ivan@flow.kg", HASH, "Иван Петров", " ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("department");
    }

    @Test
    void should_setAndClearDepartment_when_changed() {
        Curator curator = valid();

        curator.changeDepartment("Кафедра ИТ");
        assertThat(curator.getDepartment()).isEqualTo("Кафедра ИТ");

        curator.changeDepartment(null);
        assertThat(curator.getDepartment()).isNull();
    }
}
