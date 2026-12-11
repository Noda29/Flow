package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StudyGroupTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    @Test
    void should_normalizeCodeToUpperCase_when_created() {
        StudyGroup group = new StudyGroup("  d-23-2 ", NOW);

        assertThat(group.getCode()).isEqualTo("D-23-2");
        assertThat(group.getCuratorId()).isNull();
        assertThat(group.getCreatedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "D-23-2-TOO-LONG-CODE-X"})
    void should_rejectCode_when_blankOrTooLong(String code) {
        assertThatThrownBy(() -> new StudyGroup(code, NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_trackCurator_when_assignedAndRemoved() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);

        group.assignCurator(5L);
        assertThat(group.isCuratedBy(5L)).isTrue();
        assertThat(group.isCuratedBy(6L)).isFalse();

        group.removeCurator();
        assertThat(group.getCuratorId()).isNull();
        assertThat(group.isCuratedBy(5L)).isFalse();
    }

    @Test
    void should_rejectNullCurator_when_assigning() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);

        assertThatThrownBy(() -> group.assignCurator(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_keepOldCode_when_renameInvalid() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);

        assertThatThrownBy(() -> group.rename(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(group.getCode()).isEqualTo("D-23-2");
    }
}
