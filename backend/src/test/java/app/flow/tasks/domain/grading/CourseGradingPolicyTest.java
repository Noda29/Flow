package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CourseGradingPolicyTest {

    @Test
    void should_useWeighted_when_courseHasNoPolicy() {
        CourseGradingPolicy policy = CourseGradingPolicy.defaultFor(44L);

        assertThat(policy.getMethod()).isEqualTo(GradingMethod.WEIGHTED);
        assertThat(policy.strategy()).isInstanceOf(WeightedGradingStrategy.class);
    }

    @Test
    void should_buildMatchingStrategy_when_methodChosen() {
        assertThat(new CourseGradingPolicy(44L, GradingMethod.SIMPLE, null).strategy())
                .isInstanceOf(SimpleGradingStrategy.class);
        assertThat(new CourseGradingPolicy(44L, GradingMethod.BEST_N, 5).strategy())
                .isInstanceOfSatisfying(
                        BestNGradingStrategy.class, s -> assertThat(s.n()).isEqualTo(5));
    }

    @Test
    void should_requireN_when_bestN() {
        assertThatThrownBy(() -> new CourseGradingPolicy(44L, GradingMethod.BEST_N, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CourseGradingPolicy(44L, GradingMethod.BEST_N, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectN_when_methodDoesNotUseIt() {
        assertThatThrownBy(() -> new CourseGradingPolicy(44L, GradingMethod.SIMPLE, 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_keepOldMethod_when_changeInvalid() {
        CourseGradingPolicy policy = new CourseGradingPolicy(44L, GradingMethod.SIMPLE, null);

        assertThatThrownBy(() -> policy.change(GradingMethod.BEST_N, -2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> policy.change(null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(policy.getMethod()).isEqualTo(GradingMethod.SIMPLE);
        assertThat(policy.getBestN()).isNull();
    }
}
