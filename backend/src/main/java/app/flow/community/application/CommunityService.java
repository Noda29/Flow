package app.flow.community.application;

import app.flow.community.domain.Chat;
import app.flow.community.domain.ChatFactory;
import app.flow.community.domain.ChatKind;
import app.flow.community.domain.ChatMessage;
import app.flow.community.domain.ChatMessageRepository;
import app.flow.community.domain.ChatReadRepository;
import app.flow.community.domain.ChatRepository;
import app.flow.community.domain.event.DirectMessageSent;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.learning.application.CourseQueryService;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chats of the current user. Group chats are created on first use for every group the user belongs to (studies in,
 * curates or teaches); access is checked on every read and write, and a chat the user is not in answers 404.
 */
@Service
public class CommunityService {

    static final int MAX_MESSAGES = 100;
    static final int PREVIEW_LENGTH = 80;

    private final ChatRepository chats;
    private final ChatMessageRepository messages;
    private final ChatReadRepository reads;
    private final UserQueryService users;
    private final CourseQueryService courses;
    private final DomainEventPublisher events;
    private final Clock clock;
    private final ChatFactory factory = new ChatFactory();

    public CommunityService(
            ChatRepository chats,
            ChatMessageRepository messages,
            ChatReadRepository reads,
            UserQueryService users,
            CourseQueryService courses,
            DomainEventPublisher events,
            Clock clock) {
        this.chats = chats;
        this.messages = messages;
        this.reads = reads;
        this.users = users;
        this.courses = courses;
        this.events = events;
        this.clock = clock;
    }

    /** Group chats (created if missing) and direct chats, most recently active first. */
    @Transactional
    public List<ChatView> chats(Long userId) {
        Set<Long> groups = groupsOf(userId);
        List<Chat> all = new ArrayList<>(groupChatsCreatingMissing(groups));
        all.addAll(chats.findDirectChatsOf(userId));

        List<Long> chatIds = all.stream().map(Chat::getId).toList();
        Map<Long, Integer> unread = reads.unreadCounts(userId, chatIds);
        Map<Long, ChatMessage> last = messages.findLastOfChats(chatIds).stream()
                .collect(Collectors.toMap(ChatMessage::getChatId, Function.identity()));
        Map<Long, String> groupCodes = courses.groupCodes(groups);
        Map<Long, String> names = names(all.stream()
                .filter(c -> c.getKind() == ChatKind.DIRECT)
                .map(c -> c.otherParticipant(userId))
                .collect(Collectors.toSet()));

        return all.stream()
                .map(c -> {
                    ChatMessage m = last.get(c.getId());
                    String title = c.getKind() == ChatKind.GROUP
                            ? groupCodes.get(c.getStudyGroupId())
                            : names.get(c.otherParticipant(userId));
                    return new ChatView(
                            c.getId(),
                            c.getKind(),
                            title,
                            m == null ? null : preview(m.getBody()),
                            m == null ? null : m.getCreatedAt(),
                            unread.getOrDefault(c.getId(), 0));
                })
                .sorted(Comparator.comparing(
                        ChatView::lastMessageAt, Comparator.nullsLast(Comparator.<Instant>reverseOrder())))
                .toList();
    }

    /** The direct chat with another user, created on first use. */
    @Transactional
    public Long openDirect(Long userId, Long otherUserId) {
        users.getById(otherUserId); // 404 for an unknown user
        Chat candidate = factory.directChat(userId, otherUserId, clock.instant());
        Long low = candidate.getUserLow();
        Long high = candidate.getUserHigh();
        return chats.findDirect(low, high)
                .orElseGet(() -> {
                    // The other user may open the same chat at this very moment: insert-or-skip, then read back.
                    chats.insertIfAbsent(candidate);
                    return chats.findDirect(low, high)
                            .orElseThrow(() -> new IllegalStateException("direct chat vanished after insert"));
                })
                .getId();
    }

    /**
     * Without {@code afterId}: the latest messages; with it: only newer ones (polling every few seconds). Fetching
     * marks the chat as read up to the newest message returned, so an open chat never shows a badge.
     */
    @Transactional
    public List<MessageView> messages(Long userId, Long chatId, Long afterId, int limit) {
        if (limit < 1 || limit > MAX_MESSAGES) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_MESSAGES);
        }
        requireMember(userId, chatId);
        List<ChatMessage> found =
                afterId == null ? messages.findLatest(chatId, limit) : messages.findAfter(chatId, afterId, limit);
        found.stream()
                .mapToLong(ChatMessage::getId)
                .max()
                .ifPresent(newest -> reads.advance(chatId, userId, newest, clock.instant()));
        Map<Long, String> names =
                names(found.stream().map(ChatMessage::getAuthorId).collect(Collectors.toSet()));
        return found.stream().map(m -> view(m, names)).toList();
    }

    /** Saves the message; in a direct chat the other participant is notified after commit. */
    @Transactional
    public MessageView send(Long userId, Long chatId, String body) {
        Chat chat = requireMember(userId, chatId);
        ChatMessage saved = messages.save(new ChatMessage(chatId, userId, body, clock.instant()));
        chat.recipientOfMessageFrom(userId)
                .ifPresent(recipient -> events.publish(new DirectMessageSent(
                        chatId, saved.getId(), userId, recipient, saved.getBody(), saved.getCreatedAt())));
        return view(saved, names(Set.of(userId)));
    }

    // Concurrent first visits (e.g. the dashboard and the chats page at once) may both find a group chat missing;
    // insert-or-skip lets both succeed, and the second read returns the single chat either of them created.
    private List<Chat> groupChatsCreatingMissing(Set<Long> groups) {
        List<Chat> found = chats.findGroupChats(groups);
        Set<Long> withChat = found.stream().map(Chat::getStudyGroupId).collect(Collectors.toSet());
        List<Long> missing = groups.stream().filter(g -> !withChat.contains(g)).toList();
        if (missing.isEmpty()) {
            return found;
        }
        missing.forEach(g -> chats.insertIfAbsent(factory.groupChat(g, clock.instant())));
        return chats.findGroupChats(groups);
    }

    private Chat requireMember(Long userId, Long chatId) {
        return chats.findById(chatId)
                .filter(c -> c.isParticipant(userId)
                        || (c.getKind() == ChatKind.GROUP && groupsOf(userId).contains(c.getStudyGroupId())))
                .orElseThrow(() -> new NotFoundException("Чат " + chatId + " не найден"));
    }

    // Whatever does not apply to the user's role is simply empty: no switch on the role needed.
    private Set<Long> groupsOf(Long userId) {
        UserView user = users.getById(userId);
        Set<Long> groups = new HashSet<>(courses.groupIdsCuratedBy(userId));
        groups.addAll(courses.groupIdsTaughtBy(userId));
        if (user.groupId() != null) {
            groups.add(user.groupId());
        }
        return groups;
    }

    private Map<Long, String> names(Set<Long> userIds) {
        return users.findByIds(userIds).stream().collect(Collectors.toMap(UserView::id, UserView::fullName));
    }

    private static MessageView view(ChatMessage m, Map<Long, String> names) {
        return new MessageView(
                m.getId(), m.getChatId(), m.getAuthorId(), names.get(m.getAuthorId()), m.getBody(), m.getCreatedAt());
    }

    private static String preview(String body) {
        return body.length() <= PREVIEW_LENGTH ? body : body.substring(0, PREVIEW_LENGTH - 1) + "…";
    }
}
