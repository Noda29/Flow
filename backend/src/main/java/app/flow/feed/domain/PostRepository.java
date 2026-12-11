package app.flow.feed.domain;

import java.util.Optional;

public interface PostRepository {

    <P extends Post> P save(P post);

    Optional<Post> findById(Long id);

    void delete(Post post);
}
