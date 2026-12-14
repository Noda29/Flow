package app.flow.community.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChatReadMarkerTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    @Test
    void should_moveForward_when_newerMessageRead() {
        ChatReadMarker marker = new ChatReadMarker(1L, 2L, 5, T0);

        marker.advanceTo(9, T1);

        assertThat(marker.getLastReadMessageId()).isEqualTo(9);
        assertThat(marker.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void should_notMoveBack_when_olderMessageRead() {
        ChatReadMarker marker = new ChatReadMarker(1L, 2L, 5, T0);

        marker.advanceTo(3, T1);
        marker.advanceTo(5, T1);

        assertThat(marker.getLastReadMessageId()).isEqualTo(5);
        assertThat(marker.getUpdatedAt()).isEqualTo(T0);
    }

    @Test
    void should_rejectNegativeId_when_created() {
        assertThatThrownBy(() -> new ChatReadMarker(1L, 2L, -1, T0)).isInstanceOf(IllegalArgumentException.class);
    }
}
