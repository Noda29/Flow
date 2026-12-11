package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.tasks.domain.grading.SimpleGradingStrategy;
import app.flow.tasks.domain.grading.WeightedGradingStrategy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class CourseGradebookTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DEADLINE = NOW.plusSeconds(86_400);
    private static final long ANNA = 7L;
    private static final long BORIS = 8L;
    private static final long VERA = 9L;

    @Test
    void should_combineEachStudentsScores_when_strategyWeighted() {
        TeacherTask exam = task("40", "3"); // weight 3
        TeacherTask lab = task("10", "1"); // weight 1
        score(exam, ANNA, "30"); // 75 %
        score(lab, ANNA, "10"); // 100 %
        score(exam, BORIS, "20"); // 50 %, lab not scored

        List<StudentGrade> grades = new CourseGradebook(new WeightedGradingStrategy())
                .grades(List.of(exam, lab), List.of(ANNA, BORIS, VERA));

        // Anna: (0.75 * 3 + 1 * 1) / 4 = 81.25 %
        assertThat(grades.get(0)).isEqualTo(new StudentGrade(ANNA, 2, new BigDecimal("81.25")));
        assertThat(grades.get(1)).isEqualTo(new StudentGrade(BORIS, 1, new BigDecimal("50.00")));
        assertThat(grades.get(2)).isEqualTo(new StudentGrade(VERA, 0, null));
    }

    @Test
    void should_ignoreUnscoredAndUngradedWork_when_collecting() {
        TeacherTask ungraded = task(null, null);
        accept(ungraded, ANNA);
        TeacherTask graded = task("10", null);
        score(graded, ANNA, "5");

        assertThat(new CourseGradebook(new SimpleGradingStrategy()).grades(List.of(ungraded, graded), List.of(ANNA)))
                .containsExactly(new StudentGrade(ANNA, 1, new BigDecimal("50.00")));
    }

    private static TeacherTask task(String maxScore, String weight) {
        return new TeacherTask(
                "Работа",
                null,
                3L,
                44L,
                null,
                DEADLINE,
                List.of(ANNA, BORIS, VERA),
                maxScore == null ? null : new BigDecimal(maxScore),
                weight == null ? null : new BigDecimal(weight),
                NOW);
    }

    private static void score(TeacherTask task, long student, String score) {
        accept(task, student).grade(new BigDecimal(score));
    }

    private static TaskAssignment accept(TeacherTask task, long student) {
        TaskAssignment a = task.findAssignment(student).orElseThrow();
        a.advanceByStudent();
        a.advanceByStudent();
        a.accept();
        return a;
    }
}
