package app.flow.tasks.domain.grading;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * The grading method a course uses (1:1 with the course, owned by the tasks module). A course without a stored
 * policy uses {@link #defaultFor(Long)}. Not mapped: {@code updated_at} (trigger).
 */
@Entity
@Table(name = "course_grading_policies")
public class CourseGradingPolicy {

    static final GradingMethod DEFAULT_METHOD = GradingMethod.WEIGHTED;

    // Assigned, not generated: the id is the course id.
    @Id
    @Column(name = "course_offering_id")
    private Long courseOfferingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 20)
    private GradingMethod method;

    @Column(name = "best_n")
    private Integer bestN;

    /** For Hibernate only. */
    protected CourseGradingPolicy() {}

    /** {@code bestN} must be given exactly when the method needs it (BEST_N). */
    public CourseGradingPolicy(Long courseOfferingId, GradingMethod method, Integer bestN) {
        this.courseOfferingId = Objects.requireNonNull(courseOfferingId, "courseOfferingId must not be null");
        change(method, bestN);
    }

    public static CourseGradingPolicy defaultFor(Long courseOfferingId) {
        return new CourseGradingPolicy(courseOfferingId, DEFAULT_METHOD, null);
    }

    public void change(GradingMethod newMethod, Integer newBestN) {
        if (newMethod == null) {
            throw new IllegalArgumentException("method must not be null");
        }
        if (newMethod.needsN() != (newBestN != null)) {
            throw new IllegalArgumentException(
                    newMethod.needsN() ? "bestN is required for " + newMethod : "bestN is only used with BEST_N");
        }
        // Validates N (e.g. not below 1) the same way the strategy itself does.
        newMethod.strategy(newBestN);
        this.method = newMethod;
        this.bestN = newBestN;
    }

    public GradingStrategy strategy() {
        return method.strategy(bestN);
    }

    public Long getCourseOfferingId() {
        return courseOfferingId;
    }

    public GradingMethod getMethod() {
        return method;
    }

    public Integer getBestN() {
        return bestN;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CourseGradingPolicy other
                && courseOfferingId != null
                && courseOfferingId.equals(other.getCourseOfferingId());
    }

    @Override
    public int hashCode() {
        return CourseGradingPolicy.class.hashCode();
    }

    @Override
    public String toString() {
        return "CourseGradingPolicy{course=" + courseOfferingId + ", method=" + method + ", bestN=" + bestN + "}";
    }
}
