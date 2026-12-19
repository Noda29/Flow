package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What a student may hand in with «Сдать на проверку». */
class SubmissionTest {

    @Test
    void should_keepTrimmedLinkAndComment_when_valid() {
        Submission s = new Submission("  https://github.com/anna/lab  ", "  Готово  ");

        assertThat(s.link()).isEqualTo("https://github.com/anna/lab");
        assertThat(s.comment()).isEqualTo("Готово");
        assertThat(s.isEmpty()).isFalse();
    }

    @Test
    void should_beEmpty_when_onlyBlankText() {
        Submission s = new Submission("   ", "\n");

        assertThat(s).isEqualTo(Submission.NONE);
        assertThat(s.isEmpty()).isTrue();
    }

    @Test
    void should_acceptCommentWithoutLink_when_studentOnlyExplains() {
        assertThat(new Submission(null, "Сдаю на бумаге").link()).isNull();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "javascript:alert(1)",
                "file:///etc/passwd",
                "ftp://example.com/work.zip",
                "github.com/anna/lab",
                "https://",
                "https://exa mple.com"
            })
    void should_refuseLink_when_notWebAddress(String link) {
        assertThatThrownBy(() -> new Submission(link, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("https://");
    }

    @Test
    void should_refuseText_when_tooLong() {
        String longLink = "https://example.com/" + "a".repeat(Submission.MAX_LINK_LENGTH);
        String longComment = "я".repeat(Submission.MAX_COMMENT_LENGTH + 1);

        assertThatThrownBy(() -> new Submission(longLink, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Submission(null, longComment)).isInstanceOf(IllegalArgumentException.class);
    }
}
