package app.flow.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoteTagsTest {

    @Test
    void should_trimAndLowerCase_when_normalized() {
        assertThat(NoteTags.normalize(List.of("  Экзамен ", "SQL"))).containsExactly("экзамен", "sql");
    }

    @Test
    void should_keepOne_when_duplicatesAfterNormalization() {
        assertThat(NoteTags.normalize(List.of("SQL", " sql", "Sql"))).containsExactly("sql");
    }

    @Test
    void should_beEmpty_when_null() {
        assertThat(NoteTags.normalize(null)).isEmpty();
    }

    @Test
    void should_reject_when_blankTag() {
        assertThatThrownBy(() -> NoteTags.normalize(List.of("  "))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NoteTags.normalize(Arrays.asList("a", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_acceptThirtyAndReject_when_thirtyOneChars() {
        assertThat(NoteTags.normalize(List.of("x".repeat(30)))).hasSize(1);
        assertThatThrownBy(() -> NoteTags.normalize(List.of("x".repeat(31))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_acceptFiveAndReject_when_sixDistinctTags() {
        assertThat(NoteTags.normalize(List.of("a", "b", "c", "d", "e"))).hasSize(5);
        assertThatThrownBy(() -> NoteTags.normalize(List.of("a", "b", "c", "d", "e", "f")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(NoteTags.normalize(List.of("a", "b", "c", "d", "e", "A"))).hasSize(5);
    }
}
