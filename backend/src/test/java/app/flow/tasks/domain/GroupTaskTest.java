package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class GroupTaskTest extends TaskContractTest<GroupTask> {

    private static final long TEACHER = 3L;
    private static final List<Long> TEAM = List.of(7L, 8L);

    @Override
    protected GroupTask create(String title, Long courseOfferingId, Instant deadline) {
        return new GroupTask(title, null, TEACHER, courseOfferingId, deadline, TEAM, null, null, NOW);
    }

    @Override
    protected TaskKind expectedKind() {
        return TaskKind.GROUP;
    }

    @Override
    protected boolean expectedReview() {
        return true;
    }

    @Override
    protected boolean expectedBelongsToCourse() {
        return true;
    }

    @Override
    protected long expectedAuthor() {
        return TEACHER;
    }

    @Override
    protected List<Long> expectedAssignees() {
        return TEAM;
    }

    @Test
    void should_reject_when_teamHasOneStudent() {
        assertThatThrownBy(() -> new GroupTask("Проект", null, TEACHER, COURSE, DEADLINE, List.of(7L), null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least " + GroupTask.MIN_TEAM_SIZE);
    }
}
