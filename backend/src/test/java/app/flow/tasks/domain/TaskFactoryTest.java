package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TaskFactoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DEADLINE = NOW.plusSeconds(86_400);

    private final TaskFactory factory = new TaskFactory();

    @ParameterizedTest
    @EnumSource(TaskKind.class)
    void should_createSubtypeOfRequestedKind_when_draftValid(TaskKind kind) {
        Task task = factory.create(kind, validDraftFor(kind));

        assertThat(task.kind()).isEqualTo(kind);
    }

    @Test
    void should_createMatchingClasses_when_eachKindRequested() {
        assertThat(factory.create(TaskKind.PERSONAL, validDraftFor(TaskKind.PERSONAL)))
                .isInstanceOf(PersonalTask.class);
        assertThat(factory.create(TaskKind.TEACHER, validDraftFor(TaskKind.TEACHER)))
                .isInstanceOf(TeacherTask.class);
        assertThat(factory.create(TaskKind.GROUP, validDraftFor(TaskKind.GROUP)))
                .isInstanceOf(GroupTask.class);
    }

    @Test
    void should_passLessonThrough_when_teacherTaskGradesLesson() {
        TaskDraft draft = new TaskDraft("Лаба", null, 3L, 44L, 55L, DEADLINE, List.of(7L), null, null, NOW);

        assertThat(((TeacherTask) factory.create(TaskKind.TEACHER, draft)).getLessonId())
                .isEqualTo(55L);
    }

    @Test
    void should_rejectLesson_when_personalTask() {
        TaskDraft draft = new TaskDraft("Своё", null, 7L, 44L, 55L, null, null, null, null, NOW);

        assertThatThrownBy(() -> factory.create(TaskKind.PERSONAL, draft))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lessonId");
    }

    @Test
    void should_rejectStudentList_when_personalTask() {
        TaskDraft draft = new TaskDraft("Своё", null, 7L, null, null, null, List.of(8L), null, null, NOW);

        assertThatThrownBy(() -> factory.create(TaskKind.PERSONAL, draft))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("studentIds");
    }

    @Test
    void should_rejectGrading_when_personalTask() {
        TaskDraft draft = new TaskDraft("Своё", null, 7L, null, null, null, null, BigDecimal.TEN, null, NOW);

        assertThatThrownBy(() -> factory.create(TaskKind.PERSONAL, draft))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxScore");
    }

    @Test
    void should_passGradingThrough_when_teacherTask() {
        TaskDraft draft =
                new TaskDraft("Лаба", null, 3L, 44L, null, DEADLINE, List.of(7L), BigDecimal.TEN, BigDecimal.TWO, NOW);

        TeacherTask task = (TeacherTask) factory.create(TaskKind.TEACHER, draft);

        assertThat(task.getMaxScore()).isEqualByComparingTo("10");
        assertThat(task.getWeight()).isEqualByComparingTo("2");
    }

    @Test
    void should_rejectLesson_when_groupTask() {
        TaskDraft draft = new TaskDraft("Проект", null, 3L, 44L, 55L, DEADLINE, List.of(7L, 8L), null, null, NOW);

        assertThatThrownBy(() -> factory.create(TaskKind.GROUP, draft))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lessonId");
    }

    @Test
    void should_rejectMissingKindOrDraft_when_creating() {
        assertThatThrownBy(() -> factory.create(null, validDraftFor(TaskKind.TEACHER)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> factory.create(TaskKind.TEACHER, null)).isInstanceOf(NullPointerException.class);
    }

    private static TaskDraft validDraftFor(TaskKind kind) {
        return switch (kind) {
            case PERSONAL -> new TaskDraft("Своё", null, 7L, null, null, null, null, null, null, NOW);
            case TEACHER -> new TaskDraft("Эссе", null, 3L, 44L, null, DEADLINE, List.of(7L), null, null, NOW);
            case GROUP -> new TaskDraft("Проект", null, 3L, 44L, null, DEADLINE, List.of(7L, 8L), null, null, NOW);
        };
    }
}
