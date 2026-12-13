package app.flow.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Seeds the demo data on startup under the {@code demo} profile. Kept apart from {@link DemoDataSeeder} so the
 * seeding itself can be called (and tested) directly. A failure is logged, not rethrown: demo data is a convenience
 * and must not stop the application from starting.
 */
@Component
@Profile("demo")
class DemoDataRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataRunner.class);

    private final DemoDataSeeder seeder;

    DemoDataRunner(DemoDataSeeder seeder) {
        this.seeder = seeder;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            seeder.seed();
        } catch (RuntimeException ex) {
            log.error("Demo data could not be seeded; the application continues without it", ex);
        }
    }
}
