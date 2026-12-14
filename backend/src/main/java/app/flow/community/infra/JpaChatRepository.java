package app.flow.community.infra;

import app.flow.community.domain.Chat;
import app.flow.community.domain.ChatRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaChatRepository extends JpaRepository<Chat, Long>, ChatRepository {

    @Override
    default void insertIfAbsent(Chat chat) {
        insertOrSkip(
                chat.getKind().name(),
                chat.getStudyGroupId(),
                chat.getUserLow(),
                chat.getUserHigh(),
                chat.getCreatedAt());
    }

    // ON CONFLICT DO NOTHING covers both uq_chats_study_group and uq_chats_direct_pair. A concurrent uncommitted
    // insert of the same chat makes this statement wait for it, so the chat is readable right after. CASTs give the
    // nullable parameters a type, PostgreSQL cannot infer it from a bare NULL.
    @Modifying
    @Query(value = """
                    INSERT INTO chats (kind, study_group_id, user_low, user_high, created_at)
                    VALUES (CAST(:kind AS varchar), CAST(:groupId AS bigint), CAST(:userLow AS bigint),
                            CAST(:userHigh AS bigint), :createdAt)
                    ON CONFLICT DO NOTHING
                    """, nativeQuery = true)
    void insertOrSkip(
            @Param("kind") String kind,
            @Param("groupId") Long studyGroupId,
            @Param("userLow") Long userLow,
            @Param("userHigh") Long userHigh,
            @Param("createdAt") Instant createdAt);

    @Override
    default List<Chat> findGroupChats(Collection<Long> studyGroupIds) {
        return studyGroupIds.isEmpty() ? List.of() : queryGroupChats(studyGroupIds);
    }

    @Query("select c from Chat c where c.studyGroupId in :ids order by c.id")
    List<Chat> queryGroupChats(@Param("ids") Collection<Long> studyGroupIds);

    @Override
    @Query("select c from Chat c where c.userLow = :low and c.userHigh = :high")
    Optional<Chat> findDirect(@Param("low") Long userLow, @Param("high") Long userHigh);

    @Override
    @Query("select c from Chat c where c.userLow = :userId or c.userHigh = :userId order by c.id")
    List<Chat> findDirectChatsOf(@Param("userId") Long userId);
}
