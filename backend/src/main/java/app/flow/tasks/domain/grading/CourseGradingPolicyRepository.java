package app.flow.tasks.domain.grading;

import java.util.Optional;

/** Domain port for course grading policies; implemented by Spring Data in {@code tasks.infra}. */
public interface CourseGradingPolicyRepository {

    <P extends CourseGradingPolicy> P save(P policy);

    Optional<CourseGradingPolicy> findById(Long courseOfferingId);
}
