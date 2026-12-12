package app.flow.community.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Domain port for chats and their messages; Spring Data in {@code community.infra}. */
public interface ChatRepository {

    <C extends Chat> C save(C chat);

    Optional<Chat> findById(Long id);

    List<Chat> findGroupChats(Collection<Long> studyGroupIds);

    Optional<Chat> findDirect(Long userLow, Long userHigh);

    List<Chat> findDirectChatsOf(Long userId);
}
