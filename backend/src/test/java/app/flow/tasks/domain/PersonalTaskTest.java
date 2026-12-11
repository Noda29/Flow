package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PersonalTaskTest extends TaskContractTest<PersonalTask> {

    private static final long STUDENT = 7L;

    @Override
    protected PersonalTask create(String title, Long courseOfferingId, Instant deadline) {
        return new PersonalTask(title, null, STUDENT, courseOfferingId, deadline, NOW);
    }

    @Override
    protected TaskKind expectedKind() {
        return TaskKind.PERSONAL;
    }

    @Override
    protected boolean expectedReview() {
        return false;
    }

    @Override
    protected boolean expectedBelongsToCourse() {
        return false;
    }

    @Override
    protected long expectedAuthor() {
        return STUDENT;
    }

    @Override
    protected List<Long> expectedAssignees() {
        return List.of(STUDENT);
    }

    @Test
    void should_beValid_when_onlyTitleGiven() {
        PersonalTask task = new PersonalTask("Купить тетради", null, STUDENT, null, null, NOW);

        assertThat(task.getAssignments())
                .singleElement()
                .extracting(TaskAssignment::getStudentId)
                .isEqualTo(STUDENT);
        assertThat(task.isOverdueAt(NOW.plusSeconds(1_000_000))).isFalse();
    }
}
