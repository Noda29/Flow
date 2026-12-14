package app.flow.feed.infra;

import app.flow.feed.domain.AuthorCandidate;
import app.flow.feed.domain.FeedPost;
import app.flow.feed.domain.FeedScope;
import app.flow.feed.domain.FeedStore;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Feed read model, likes and follows in plain SQL (composite keys, no entities needed). */
@Repository
class JdbcFeedStore implements FeedStore {

    // FOLLOWING = my own posts plus authors I follow; ALL = everything.
    private static final String VISIBLE = """
            FROM posts p
            WHERE CAST(:scope AS text) = 'ALL'
               OR p.author_id = :viewer
               OR EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = :viewer AND f.author_id = p.author_id)
            """;

    private final JdbcClient jdbc;

    JdbcFeedStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<FeedPost> feed(Long viewerId, FeedScope scope, int page, int size) {
        return jdbc.sql("""
                        WITH page AS (
                            SELECT p.id, p.author_id, p.body, p.created_at
                        """ + VISIBLE + """
                            ORDER BY p.created_at DESC, p.id DESC
                            LIMIT :size OFFSET :offset)
                        SELECT pg.id, pg.author_id, u.full_name AS author_name, pg.body, pg.created_at,
                               count(l.user_id)                                  AS likes,
                               (SELECT count(*) FROM post_comments c WHERE c.post_id = pg.id) AS comments,
                               coalesce(bool_or(l.user_id = :viewer), false)     AS liked_by_me
                        FROM page pg
                                 JOIN users u ON u.id = pg.author_id
                                 LEFT JOIN post_likes l ON l.post_id = pg.id
                        GROUP BY pg.id, pg.author_id, u.full_name, pg.body, pg.created_at
                        ORDER BY pg.created_at DESC, pg.id DESC
                        """)
                .param("viewer", viewerId)
                .param("scope", scope.name())
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, n) -> new FeedPost(
                        rs.getLong("id"),
                        rs.getLong("author_id"),
                        rs.getString("author_name"),
                        rs.getString("body"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getLong("likes"),
                        rs.getLong("comments"),
                        rs.getBoolean("liked_by_me")))
                .list();
    }

    @Override
    public long count(Long viewerId, FeedScope scope) {
        return jdbc.sql("SELECT count(*) " + VISIBLE)
                .param("viewer", viewerId)
                .param("scope", scope.name())
                .query(Long.class)
                .single();
    }

    @Override
    public void like(Long postId, Long userId) {
        jdbc.sql("INSERT INTO post_likes (post_id, user_id) VALUES (:p, :u) ON CONFLICT DO NOTHING")
                .param("p", postId)
                .param("u", userId)
                .update();
    }

    @Override
    public void unlike(Long postId, Long userId) {
        jdbc.sql("DELETE FROM post_likes WHERE post_id = :p AND user_id = :u")
                .param("p", postId)
                .param("u", userId)
                .update();
    }

    @Override
    public void follow(Long followerId, Long authorId) {
        jdbc.sql("INSERT INTO follows (follower_id, author_id) VALUES (:f, :a) ON CONFLICT DO NOTHING")
                .param("f", followerId)
                .param("a", authorId)
                .update();
    }

    @Override
    public void unfollow(Long followerId, Long authorId) {
        jdbc.sql("DELETE FROM follows WHERE follower_id = :f AND author_id = :a")
                .param("f", followerId)
                .param("a", authorId)
                .update();
    }

    @Override
    public Set<Long> followedBy(Long followerId) {
        return new HashSet<>(jdbc.sql("SELECT author_id FROM follows WHERE follower_id = :f")
                .param("f", followerId)
                .query(Long.class)
                .list());
    }

    @Override
    public List<AuthorCandidate> authorsOfGroup(Long groupId) {
        return jdbc.sql("""
                        SELECT u.id AS author_id, count(p.id) AS score
                        FROM users u
                                 JOIN posts p ON p.author_id = u.id
                        WHERE u.group_id = :groupId
                        GROUP BY u.id
                        """)
                .param("groupId", groupId)
                .query((rs, n) -> new AuthorCandidate(rs.getLong("author_id"), rs.getLong("score")))
                .list();
    }

    @Override
    public List<AuthorCandidate> mostLikedSince(Instant since) {
        return jdbc.sql("""
                        SELECT p.author_id, count(*) AS score
                        FROM posts p
                                 JOIN post_likes l ON l.post_id = p.id
                        WHERE p.created_at >= :since
                        GROUP BY p.author_id
                        """)
                .param("since", Timestamp.from(since))
                .query((rs, n) -> new AuthorCandidate(rs.getLong("author_id"), rs.getLong("score")))
                .list();
    }
}
