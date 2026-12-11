package app.flow.tasks.infra;

import app.flow.tasks.domain.grading.CourseGradingPolicy;
import app.flow.tasks.domain.grading.CourseGradingPolicyRepository;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaCourseGradingPolicyRepository
        extends JpaRepository<CourseGradingPolicy, Long>, CourseGradingPolicyRepository {}
