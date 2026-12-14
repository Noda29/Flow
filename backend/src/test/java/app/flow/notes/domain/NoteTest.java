package app.flow.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoteTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    @Test
    void should_trimTitleAndAllowEmptyContent_when_created() {
        Note note = new Note(7L, "  Конспект  ", null, null, false, null, NOW);

        assertThat(note.getTitle()).isEqualTo("Конспект");
        assertThat(note.getContent()).isNull();
        assertThat(note.isOwnedBy(7L)).isTrue();
    }

    @Test
    void should_changeNothing_when_editInvalid() {
        Note note = new Note(7L, "Конспект", "текст", 44L, false, null, NOW);

        assertThatThrownBy(() -> note.edit(" ", "новый", null, true, List.of("a")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(note.getContent()).isEqualTo("текст");
        assertThat(note.getCourseOfferingId()).isEqualTo(44L);
        assertThat(note.isPinned()).isFalse();
        assertThat(note.getTags()).isEmpty();
    }

    @Test
    void should_pinAndTag_when_edited() {
        Note note = new Note(7L, "t", null, null, false, List.of("бд"), NOW);

        note.edit("t", null, null, true, List.of("ооп", "экзамен"));

        assertThat(note.isPinned()).isTrue();
        assertThat(note.getTags()).containsExactly("ооп", "экзамен");
    }

    @Test
    void should_rejectContent_when_tooLong() {
        String text = "x".repeat(Note.CONTENT_MAX_LENGTH + 1);

        assertThatThrownBy(() -> new Note(7L, "t", text, null, false, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
