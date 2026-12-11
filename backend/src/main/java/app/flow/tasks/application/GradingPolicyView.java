package app.flow.tasks.application;

import app.flow.tasks.domain.grading.CourseGradingPolicy;
import app.flow.tasks.domain.grading.GradingMethod;

public record GradingPolicyView(Long courseId, GradingMethod method, Integer bestN) {

    static GradingPolicyView of(CourseGradingPolicy policy) {
        return new GradingPolicyView(policy.getCourseOfferingId(), policy.getMethod(), policy.getBestN());
    }
}
