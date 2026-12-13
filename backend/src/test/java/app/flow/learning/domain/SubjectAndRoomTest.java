package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SubjectAndRoomTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    @Nested
    class SubjectTests {

        @Test
        void should_trimName_when_created() {
            assertThat(new Subject("  Типографика ", NOW).getName()).isEqualTo("Типографика");
        }

        @Test
        void should_rejectName_when_blank() {
            assertThatThrownBy(() -> new Subject(" ", NOW)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void should_rejectName_when_longerThanColumn() {
            String name = "x".repeat(Subject.NAME_MAX_LENGTH + 1);

            assertThatThrownBy(() -> new Subject(name, NOW)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void should_changeName_when_renamed() {
            Subject subject = new Subject("UX", NOW);

            subject.rename("UX-UI");

            assertThat(subject.getName()).isEqualTo("UX-UI");
        }
    }

    @Nested
    class RoomTests {

        @Test
        void should_allowUnknownCapacity_when_created() {
            Room room = new Room("209", null, NOW);

            assertThat(room.getCapacity()).isNull();
            assertThat(room.canHost(500)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void should_rejectCapacity_when_notPositive(int capacity) {
            assertThatThrownBy(() -> new Room("209", capacity, NOW)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void should_checkFit_when_capacityKnown() {
            Room room = new Room("209", 30, NOW);

            assertThat(room.canHost(30)).isTrue();
            assertThat(room.canHost(31)).isFalse();
        }

        @Test
        void should_changeCapacity_when_valid() {
            Room room = new Room("209", 30, NOW);

            room.changeCapacity(16);
            assertThat(room.canHost(17)).isFalse();

            room.changeCapacity(null);
            assertThat(room.canHost(17)).isTrue();
        }

        @Test
        void should_keepOldCapacity_when_changeInvalid() {
            Room room = new Room("209", 30, NOW);

            assertThatThrownBy(() -> room.changeCapacity(0)).isInstanceOf(IllegalArgumentException.class);
            assertThat(room.getCapacity()).isEqualTo(30);
        }

        @Test
        void should_replaceCodeAndCapacity_when_updated() {
            Room room = new Room("209", 30, NOW);

            room.update(" 210 ", null);

            assertThat(room.getCode()).isEqualTo("210");
            assertThat(room.getCapacity()).isNull();
        }

        @Test
        void should_changeNothing_when_updateHasInvalidCapacity() {
            Room room = new Room("209", 30, NOW);

            assertThatThrownBy(() -> room.update("210", -1)).isInstanceOf(IllegalArgumentException.class);
            assertThat(room.getCode()).isEqualTo("209");
            assertThat(room.getCapacity()).isEqualTo(30);
        }
    }
}
