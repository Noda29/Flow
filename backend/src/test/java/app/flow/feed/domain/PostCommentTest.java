package app.flow.feed.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PostCommentTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void should_trimBody_when_created() {
        PostComment c = new PostComment(1L, 2L, "  Привет  ", NOW);

        assertThat(c.getBody()).isEqualTo("Привет");
        assertThat(c.getPostId()).isEqualTo(1L);
        assertThat(c.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void should_rejectBlankBody_when_created() {
        assertThatThrownBy(() -> new PostComment(1L, 2L, "   ", NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectTooLongBody_when_created() {
        assertThatThrownBy(() -> new PostComment(1L, 2L, "x".repeat(1001), NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new PostComment(1L, 2L, "x".repeat(1000), NOW).getBody()).hasSize(1000);
    }

    @Test
    void should_rejectNulls_when_created() {
        assertThatThrownBy(() -> new PostComment(null, 2L, "a", NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PostComment(1L, null, "a", NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PostComment(1L, 2L, "a", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_allowDeleteOnlyForCommentAuthorAndPostAuthor() {
        Post post = new Post(10L, "post", NOW);
        PostComment c = new PostComment(1L, 2L, "a", NOW);

        assertThat(c.canBeDeletedBy(2L, post)).isTrue();
        assertThat(c.canBeDeletedBy(10L, post)).isTrue();
        assertThat(c.canBeDeletedBy(3L, post)).isFalse();
    }
}
