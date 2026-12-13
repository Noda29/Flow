package app.flow.community.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Domain port for chats and their messages; Spring Data in {@code community.infra}. */
public interface ChatRepository {

    <C extends Chat> C save(C chat);

    /**
     * Stores the chat unless an equal one (same group, or same pair of users) already exists. Safe when two requests
     * create the same chat at once: the loser does nothing instead of failing on the unique constraint. Read the chat
     * back afterwards to get its id.
     */
    void insertIfAbsent(Chat chat);

    Optional<Chat> findById(Long id);

    List<Chat> findGroupChats(Collection<Long> studyGroupIds);

    Optional<Chat> findDirect(Long userLow, Long userHigh);

    List<Chat> findDirectChatsOf(Long userId);
}
