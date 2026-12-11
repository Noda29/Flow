package app.flow.assistant.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.assistant.domain.RiskFeatures;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The Java feature list and the view's feature columns are one contract: same names, same order, all floats. */
@IntegrationTest
class RiskFeaturesContractIT {

    private final JdbcClient jdbc;

    @Autowired
    RiskFeaturesContractIT(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Test
    void should_matchViewFeatureColumns_when_comparedInOrder() {
        List<String> viewFeatures = jdbc.sql("""
                        select column_name from information_schema.columns
                        where table_name = 'v_task_features'
                          and column_name not in ('assignment_id', 'task_id', 'student_id', 'deadline', 'missed_deadline')
                        order by ordinal_position""").query(String.class).list();
        List<String> types = jdbc.sql("""
                        select distinct data_type from information_schema.columns
                        where table_name = 'v_task_features' and column_name in (:names)""")
                .param("names", RiskFeatures.NAMES)
                .query(String.class)
                .list();

        assertThat(viewFeatures).containsExactlyElementsOf(RiskFeatures.NAMES);
        assertThat(types).containsExactly("double precision");
    }
}
