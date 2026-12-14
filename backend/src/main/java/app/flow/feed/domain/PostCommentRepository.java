package app.flow.feed.domain;

import java.util.List;
import java.util.Optional;

public interface PostCommentRepository {

    <C extends PostComment> C save(C comment);

    Optional<PostComment> findById(Long id);

    void delete(PostComment comment);

    /** Oldest first, one page. */
    List<PostComment> findPage(Long postId, int page, int size);

    long countByPostId(Long postId);
}
