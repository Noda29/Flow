package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RuleBasedRiskScorerTest {

    private final RuleBasedRiskScorer scorer = new RuleBasedRiskScorer();

    /** A calm baseline: a week left, in progress, no other work, a clean history. */
    private static RiskFeatures calm() {
        return new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 0, 0, 1);
    }

    @Test
    void should_markNoRisk_when_workAccepted() {
        RiskFeatures done = new RiskFeatures(1L, 14, -5, 3, 1, 0, 1, 1, 0, 1, 0);

        assertThat(scorer.score(done).probability()).isZero();
    }

    @Test
    void should_markCertainMiss_when_openWorkIsOverdue() {
        RiskFeatures overdue = new RiskFeatures(1L, 14, -1, 1, 1, 0, 1, 1, 0, 0, 1);

        RiskScore score = scorer.score(overdue);

        assertThat(score.probability()).isEqualTo(1);
        assertThat(score.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(score.scorer()).isEqualTo(ScorerKind.RULE_BASED);
    }

    @Test
    void should_beLow_when_calm() {
        assertThat(scorer.score(calm()).level()).isEqualTo(RiskLevel.LOW);
    }

    @Test
    void should_beHigh_when_notStartedHoursBeforeDeadlineWithLateHistory() {
        RiskFeatures urgent = new RiskFeatures(1L, 7, 12, 0, 100, 0, 1, 1, 2, 0.5, 0.6);

        assertThat(scorer.score(urgent).level()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void should_lowerRisk_when_workSubmitted() {
        RiskFeatures inProgress = new RiskFeatures(1L, 7, 20, 1, 5, 0, 1, 1, 0, 0, 1);
        RiskFeatures submitted = new RiskFeatures(1L, 7, 20, 2, 5, 0, 1, 1, 0, 0, 1);

        assertThat(scorer.score(submitted).probability())
                .isLessThan(scorer.score(inProgress).probability());
    }

    @Test
    void should_growWithLoadAndPoorHistory_when_otherwiseEqual() {
        RiskFeatures busy = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 3, 0, 1);
        RiskFeatures lateBefore = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 0, 0.8, 1);
        RiskFeatures lowScores = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 0, 0, 0.3);
        double base = scorer.score(calm()).probability();

        assertThat(scorer.score(busy).probability()).isGreaterThan(base);
        assertThat(scorer.score(lateBefore).probability()).isGreaterThan(base);
        assertThat(scorer.score(lowScores).probability()).isGreaterThan(base);
    }

    @Test
    void should_capLoadEffect_when_veryManyParallelTasks() {
        RiskFeatures five = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 5, 0, 1);
        RiskFeatures fifty = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 50, 0, 1);

        assertThat(scorer.score(fifty).probability())
                .isEqualTo(scorer.score(five).probability());
    }
}
