package app.flow.community.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChatFactoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private final ChatFactory factory = new ChatFactory();

    @Test
    void should_orderPair_when_directChatCreatedFromEitherSide() {
        Chat ab = factory.directChat(9L, 4L, NOW);
        Chat ba = factory.directChat(4L, 9L, NOW);

        assertThat(ab.getUserLow()).isEqualTo(4L);
        assertThat(ab.getUserHigh()).isEqualTo(9L);
        assertThat(ba.getUserLow()).isEqualTo(ab.getUserLow());
        assertThat(ab.otherParticipant(4L)).isEqualTo(9L);
        assertThat(ab.otherParticipant(9L)).isEqualTo(4L);
        assertThat(ab.isParticipant(5L)).isFalse();
        assertThatThrownBy(() -> ab.otherParticipant(5L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_writingToYourself() {
        assertThatThrownBy(() -> factory.directChat(4L, 4L, NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_haveNoParticipants_when_groupChat() {
        Chat group = factory.groupChat(11L, NOW);

        assertThat(group.getKind()).isEqualTo(ChatKind.GROUP);
        assertThat(group.isParticipant(4L)).isFalse();
        assertThatThrownBy(() -> group.otherParticipant(4L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectBlankMessage_when_sending() {
        assertThatThrownBy(() -> new ChatMessage(1L, 4L, "  ", NOW)).isInstanceOf(IllegalArgumentException.class);
    }
}
