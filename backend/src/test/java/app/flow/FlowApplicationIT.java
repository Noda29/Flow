package app.flow;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Smoke test: the full Spring context starts against a real PostgreSQL and Flyway applies migrations. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FlowApplicationIT {

    private final Flyway flyway;

    @Autowired
    FlowApplicationIT(Flyway flyway) {
        this.flyway = flyway;
    }

    @Test
    void should_applyAllMigrations_when_contextStarts() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).isNotEmpty();
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(flyway.info().pending()).isEmpty();
    }
}
