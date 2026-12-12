package app.flow.community.domain;

import java.time.Instant;
import java.util.Objects;

/** Factory: the only way to create chats, one method per kind, each producing a valid shape. */
public class ChatFactory {

    public Chat groupChat(Long studyGroupId, Instant now) {
        return new Chat(ChatKind.GROUP, Objects.requireNonNull(studyGroupId, "studyGroupId"), null, null, now);
    }

    /** The pair is ordered (smaller id first), so A→B and B→A are the same chat. */
    public Chat directChat(Long firstUserId, Long secondUserId, Instant now) {
        Objects.requireNonNull(firstUserId, "firstUserId");
        Objects.requireNonNull(secondUserId, "secondUserId");
        if (firstUserId.equals(secondUserId)) {
            throw new IllegalArgumentException("Нельзя написать самому себе");
        }
        return new Chat(
                ChatKind.DIRECT, null, Math.min(firstUserId, secondUserId), Math.max(firstUserId, secondUserId), now);
    }
}
