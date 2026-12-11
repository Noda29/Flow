package app.flow.assistant.domain;

import java.util.List;

/** Port: reads model input from {@code v_task_features} (the single source of features for Java and ML). */
public interface RiskFeatureSource {

    /** Every assignment of the student that has a deadline, done ones included. */
    List<RiskFeatures> ofStudent(Long studentId);
}
