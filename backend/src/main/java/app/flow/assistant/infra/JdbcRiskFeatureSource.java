package app.flow.assistant.infra;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads {@code v_task_features}; the column list is built from {@link RiskFeatures#NAMES}, so order cannot drift. */
@Repository
class JdbcRiskFeatureSource implements RiskFeatureSource {

    private static final String SQL = "SELECT assignment_id, " + String.join(", ", RiskFeatures.NAMES)
            + " FROM v_task_features WHERE student_id = :studentId ORDER BY assignment_id";

    private final JdbcClient jdbc;

    JdbcRiskFeatureSource(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RiskFeatures> ofStudent(Long studentId) {
        return jdbc.sql(SQL)
                .param("studentId", studentId)
                .query((rs, n) -> {
                    double[] values = new double[RiskFeatures.NAMES.size()];
                    for (int i = 0; i < values.length; i++) {
                        values[i] = rs.getDouble(RiskFeatures.NAMES.get(i));
                    }
                    return RiskFeatures.ofRounded(rs.getLong("assignment_id"), values);
                })
                .list();
    }
}
