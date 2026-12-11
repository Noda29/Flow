package app.flow.community.infra;

import app.flow.community.domain.Chat;
import app.flow.community.domain.ChatRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaChatRepository extends JpaRepository<Chat, Long>, ChatRepository {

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
