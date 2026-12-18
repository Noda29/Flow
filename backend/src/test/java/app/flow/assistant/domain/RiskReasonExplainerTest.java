package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RiskReasonExplainerTest {

    private final RiskReasonExplainer explainer = new RiskReasonExplainer();

    /** Only the features the explainer reads; the rest is fixed. Defaults of {@link Calm} give no reason at all. */
    private record Calm(
            double hoursLeft,
            double statusRank,
            double parallelLoad,
            double pastLateRatio,
            double attendance,
            double absences,
            double rework,
            double lessons,
            double courseScore) {

        static Calm task() {
            return new Calm(168, 1, 0, 0, 1, 0, 0, 0, 1);
        }

        RiskFeatures features() {
            return new RiskFeatures(
                    1L,
                    14,
                    hoursLeft,
                    statusRank,
                    10,
                    0,
                    1,
                    1,
                    parallelLoad,
                    pastLateRatio,
                    1,
                    attendance,
                    absences,
                    rework,
                    lessons,
                    courseScore);
        }

        Calm hoursLeft(double v) {
            return new Calm(
                    v, statusRank, parallelLoad, pastLateRatio, attendance, absences, rework, lessons, courseScore);
        }

        Calm statusRank(double v) {
            return new Calm(
                    hoursLeft, v, parallelLoad, pastLateRatio, attendance, absences, rework, lessons, courseScore);
        }

        Calm parallelLoad(double v) {
            return new Calm(
                    hoursLeft, statusRank, v, pastLateRatio, attendance, absences, rework, lessons, courseScore);
        }

        Calm pastLateRatio(double v) {
            return new Calm(hoursLeft, statusRank, parallelLoad, v, attendance, absences, rework, lessons, courseScore);
        }

        Calm attendance(double v) {
            return new Calm(
                    hoursLeft, statusRank, parallelLoad, pastLateRatio, v, absences, rework, lessons, courseScore);
        }

        Calm absences(double v) {
            return new Calm(
                    hoursLeft, statusRank, parallelLoad, pastLateRatio, attendance, v, rework, lessons, courseScore);
        }

        Calm rework(double v) {
            return new Calm(
                    hoursLeft, statusRank, parallelLoad, pastLateRatio, attendance, absences, v, lessons, courseScore);
        }

        Calm lessons(double v) {
            return new Calm(
                    hoursLeft, statusRank, parallelLoad, pastLateRatio, attendance, absences, rework, v, courseScore);
        }

        Calm courseScore(double v) {
            return new Calm(
                    hoursLeft, statusRank, parallelLoad, pastLateRatio, attendance, absences, rework, lessons, v);
        }
    }

    @Test
    void should_giveNoReasons_when_taskIsCalm() {
        assertThat(explainer.explain(Calm.task().features())).isEmpty();
    }

    @Test
    void should_giveNoReasons_when_workAccepted() {
        RiskFeatures done = Calm.task().hoursLeft(-5).statusRank(3).rework(2).features();

        assertThat(explainer.explain(done)).isEmpty();
    }

    @Test
    void should_reject_when_featuresMissing() {
        assertThatThrownBy(() -> explainer.explain(null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "-0.5, Дедлайн уже прошёл",
        "0,    До дедлайна менее 24 ч",
        "23.9, До дедлайна менее 24 ч",
    })
    void should_explainDeadline_when_closeOrPassed(double hoursLeft, String reason) {
        assertThat(explainer.explain(Calm.task().hoursLeft(hoursLeft).features()))
                .containsExactly(reason);
    }

    @Test
    void should_notMentionDeadline_when_workIsAlreadySubmitted() {
        assertThat(explainer.explain(Calm.task().statusRank(2).hoursLeft(-5).features()))
                .isEmpty();
        assertThat(explainer.explain(Calm.task().statusRank(2).hoursLeft(5).features()))
                .isEmpty();
        // Other academic factors still show up for submitted work.
        assertThat(explainer.explain(
                        Calm.task().statusRank(2).hoursLeft(-5).rework(1).features()))
                .containsExactly("Возвращалась на доработку (1)");
    }

    @Test
    void should_notMentionDeadline_when_dayOrMoreLeft() {
        assertThat(explainer.explain(Calm.task().hoursLeft(24).features())).isEmpty();
    }

    @Test
    void should_warnNotStarted_when_threeDaysOrLessLeft() {
        assertThat(explainer.explain(Calm.task().statusRank(0).hoursLeft(72).features()))
                .containsExactly("Задача ещё не взята в работу");
        assertThat(explainer.explain(Calm.task().statusRank(0).hoursLeft(72.1).features()))
                .isEmpty();
        assertThat(explainer.explain(Calm.task().statusRank(1).hoursLeft(48).features()))
                .isEmpty();
    }

    @Test
    void should_countRework_when_returnedForRevision() {
        assertThat(explainer.explain(Calm.task().rework(2).features()))
                .containsExactly("Возвращалась на доработку (2)");
    }

    @Test
    void should_showAttendancePercent_when_belowThreshold() {
        assertThat(explainer.explain(Calm.task().attendance(0.6249).features()))
                .containsExactly("Посещаемость 62% за 30 дней");
        assertThat(explainer.explain(Calm.task().attendance(0.744).features()))
                .containsExactly("Посещаемость 74% за 30 дней");
        // 0.746 rounds to 75 %, so it must not say «Посещаемость 75%» under a < 75 % rule.
        assertThat(explainer.explain(Calm.task().attendance(0.746).features())).isEmpty();
        assertThat(explainer.explain(Calm.task().attendance(0.75).features())).isEmpty();
    }

    @Test
    void should_ignoreNaNInfiniteAndNegativeValues_when_featuresAreBroken() {
        RiskFeatures nans = new RiskFeatures(
                1L,
                Double.NaN,
                Double.NaN,
                0,
                Double.NaN,
                0,
                1,
                1,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN);
        RiskFeatures negativesAndInf = Calm.task()
                .attendance(-0.2)
                .courseScore(-0.5)
                .absences(-3)
                .rework(Double.POSITIVE_INFINITY)
                .parallelLoad(Double.POSITIVE_INFINITY)
                .lessons(Double.POSITIVE_INFINITY)
                .features();

        assertThat(explainer.explain(nans)).isEmpty();
        assertThat(explainer.explain(negativesAndInf)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"2, 2 прогула за 2 недели", "5, 5 прогулов за 2 недели", "21, 21 прогул за 2 недели"})
    void should_countAbsences_when_twoOrMore(double absences, String reason) {
        assertThat(explainer.explain(Calm.task().absences(absences).features())).containsExactly(reason);
    }

    @Test
    void should_ignoreSingleAbsence_when_onlyOne() {
        assertThat(explainer.explain(Calm.task().absences(1).features())).isEmpty();
    }

    @Test
    void should_mentionLateHistory_when_ratioAtLeastFortyPercent() {
        assertThat(explainer.explain(Calm.task().pastLateRatio(0.4).features()))
                .containsExactly("Частые опоздания в прошлых работах");
        assertThat(explainer.explain(Calm.task().pastLateRatio(0.39).features()))
                .isEmpty();
    }

    @Test
    void should_mentionLowCourseScore_when_belowThreshold() {
        assertThat(explainer.explain(Calm.task().courseScore(0.64).features()))
                .containsExactly("Низкий средний балл по курсу");
        assertThat(explainer.explain(Calm.task().courseScore(0.65).features())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"3, Высокая нагрузка: ещё 3 задачи рядом", "5, Высокая нагрузка: ещё 5 задач рядом"})
    void should_mentionParallelLoad_when_threeOrMore(double load, String reason) {
        assertThat(explainer.explain(Calm.task().parallelLoad(load).features())).containsExactly(reason);
        assertThat(explainer.explain(Calm.task().parallelLoad(2).features())).isEmpty();
    }

    @Test
    void should_mentionBusySchedule_when_sixOrMoreLessons() {
        assertThat(explainer.explain(Calm.task().lessons(6).features()))
                .containsExactly("Плотное расписание: 6 пар до дедлайна");
        assertThat(explainer.explain(Calm.task().lessons(5).features())).isEmpty();
    }

    @Test
    void should_keepThreeMostImportant_when_manyReasonsApply() {
        RiskFeatures everything = Calm.task()
                .hoursLeft(10)
                .statusRank(0)
                .rework(1)
                .attendance(0.5)
                .absences(3)
                .pastLateRatio(0.9)
                .courseScore(0.3)
                .parallelLoad(4)
                .lessons(8)
                .features();

        assertThat(explainer.explain(everything))
                .hasSize(RiskReasonExplainer.MAX_REASONS)
                .containsExactly(
                        "До дедлайна менее 24 ч", "Задача ещё не взята в работу", "Возвращалась на доработку (1)");
    }

    @Test
    void should_orderByPriority_when_lowerRulesApply() {
        RiskFeatures f = Calm.task()
                .lessons(7)
                .parallelLoad(3)
                .courseScore(0.5)
                .absences(2)
                .features();

        assertThat(explainer.explain(f))
                .containsExactly(
                        "2 прогула за 2 недели",
                        "Низкий средний балл по курсу",
                        "Высокая нагрузка: ещё 3 задачи рядом");
    }
}
