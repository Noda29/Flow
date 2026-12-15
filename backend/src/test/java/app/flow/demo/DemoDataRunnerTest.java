package app.flow.demo;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

/** Demo data is a convenience: a failing seed is logged and the application still starts. */
class DemoDataRunnerTest {

    private final DemoDataSeeder seeder = mock(DemoDataSeeder.class);
    private final DemoDataRunner runner = new DemoDataRunner(seeder);

    @Test
    void should_seed_when_applicationStarts() {
        runner.run(new DefaultApplicationArguments());

        verify(seeder).seed();
    }

    @Test
    void should_notStopStartup_when_seedingFails() {
        when(seeder.seed()).thenThrow(new IllegalStateException("database is read-only"));

        assertThatCode(() -> runner.run(new DefaultApplicationArguments())).doesNotThrowAnyException();
        verify(seeder).seed();
    }
}
