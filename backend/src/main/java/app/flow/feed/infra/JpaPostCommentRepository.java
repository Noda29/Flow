package app.flow.feed.infra;

import app.flow.feed.domain.PostComment;
import app.flow.feed.domain.PostCommentRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Served by the index {@code ix_post_comments_post_created (post_id, created_at, id)}. */
interface JpaPostCommentRepository extends JpaRepository<PostComment, Long>, PostCommentRepository {

    @Query("select c from PostComment c where c.postId = :postId order by c.createdAt asc, c.id asc")
    List<PostComment> findOrdered(@Param("postId") Long postId, PageRequest pageable);

    @Override
    default List<PostComment> findPage(Long postId, int page, int size) {
        return findOrdered(postId, PageRequest.of(page, size));
    }

    @Override
    long countByPostId(Long postId);
}
