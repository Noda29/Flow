package app.flow.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.DiscriminatorValue;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Contract every {@link User} subtype must honour (Liskov substitution). Each subtype test extends this class,
 * so all of these checks run once per subtype.
 */
abstract class UserContractTest<T extends User> {

    static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    static final String HASH = "$2a$10$abcdefghijklmnopqrstuv";

    /** Creates a valid subtype instance with the given common fields. */
    protected abstract T create(String email, String passwordHash, String fullName, Instant createdAt);

    protected abstract Role expectedRole();

    protected T valid() {
        return create("ivan@flow.kg", HASH, "Иван Петров", NOW);
    }

    @Test
    void should_returnOwnRole_when_asked() {
        assertThat(valid().role()).isEqualTo(expectedRole());
    }

    @Test
    void should_haveDiscriminatorEqualToRoleName_when_mapped() {
        DiscriminatorValue discriminator = valid().getClass().getAnnotation(DiscriminatorValue.class);

        assertThat(discriminator).isNotNull();
        assertThat(discriminator.value()).isEqualTo(expectedRole().name());
    }

    @Test
    void should_keepCommonFields_when_created() {
        T user = valid();

        assertThat(user.getEmail()).isEqualTo("ivan@flow.kg");
        assertThat(user.getPasswordHash()).isEqualTo(HASH);
        assertThat(user.getFullName()).isEqualTo("Иван Петров");
        assertThat(user.getCreatedAt()).isEqualTo(NOW);
        assertThat(user.getId()).isNull();
    }

    @Test
    void should_normalizeEmail_when_mixedCaseWithSpaces() {
        T user = create("  Ivan.Petrov@Flow.KG ", HASH, "Иван Петров", NOW);

        assertThat(user.getEmail()).isEqualTo("ivan.petrov@flow.kg");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "no-at-sign", "a@b", "a b@flow.kg", "a@@flow.kg"})
    void should_rejectEmail_when_blankOrMalformed(String email) {
        assertThatThrownBy(() -> create(email, HASH, "Иван Петров", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
    }

    @Test
    void should_rejectEmail_when_longerThanColumn() {
        String email = "a".repeat(User.EMAIL_MAX_LENGTH) + "@flow.kg";

        assertThatThrownBy(() -> create(email, HASH, "Иван Петров", NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void should_rejectFullName_when_blank(String fullName) {
        assertThatThrownBy(() -> create("ivan@flow.kg", HASH, fullName, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fullName");
    }

    @ParameterizedTest
    @NullAndEmptySource
    void should_rejectPasswordHash_when_blank(String hash) {
        assertThatThrownBy(() -> create("ivan@flow.kg", hash, "Иван Петров", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("passwordHash");
    }

    @Test
    void should_rejectCreation_when_createdAtIsNull() {
        assertThatThrownBy(() -> create("ivan@flow.kg", HASH, "Иван Петров", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_trimAndUpdateName_when_renamed() {
        T user = valid();

        user.rename("  Иван Сидоров ");

        assertThat(user.getFullName()).isEqualTo("Иван Сидоров");
    }

    @Test
    void should_keepOldName_when_renameIsBlank() {
        T user = valid();

        assertThatThrownBy(() -> user.rename(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(user.getFullName()).isEqualTo("Иван Петров");
    }

    @Test
    void should_replaceHash_when_passwordChanged() {
        T user = valid();

        user.changePasswordHash("$2a$10$newhash");

        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$newhash");
    }

    @Test
    void should_beEqualOnlyToItself_when_unsaved() {
        T user = valid();

        assertThat(user).isEqualTo(user).isNotEqualTo(valid());
    }
}
