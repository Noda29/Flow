package app.flow.feed.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostComment;
import app.flow.feed.domain.PostCommentRepository;
import app.flow.feed.domain.PostRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class PostCommentRepositoryIT {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    private final PostCommentRepository comments;
    private final PostRepository posts;
    private final JdbcClient jdbc;

    private long author;
    private long postId;

    @Autowired
    PostCommentRepositoryIT(PostCommentRepository comments, PostRepository posts, JdbcClient jdbc) {
        this.comments = comments;
        this.posts = posts;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        author = jdbc.sql("insert into users (role, email, password_hash, full_name) "
                        + "values ('ADMIN', 'a@flow.kg', 'x', 'Анна') returning id")
                .query(Long.class)
                .single();
        postId = posts.save(new Post(author, "Пост", T0)).getId();
    }

    @Test
    void should_pageOldestFirstAndCount_when_postHasComments() {
        comments.save(new PostComment(postId, author, "второй", T0.plusSeconds(10)));
        comments.save(new PostComment(postId, author, "первый", T0.plusSeconds(1)));
        comments.save(new PostComment(postId, author, "третий", T0.plusSeconds(20)));

        assertThat(comments.findPage(postId, 0, 2))
                .extracting(PostComment::getBody)
                .containsExactly("первый", "второй");
        assertThat(comments.findPage(postId, 1, 2))
                .extracting(PostComment::getBody)
                .containsExactly("третий");
        assertThat(comments.countByPostId(postId)).isEqualTo(3);
    }

    @Test
    void should_deleteComments_when_postIsDeleted() {
        comments.save(new PostComment(postId, author, "x", T0));
        jdbc.sql("delete from posts where id = :id").param("id", postId).update();

        assertThat(comments.countByPostId(postId)).isZero();
    }
}
