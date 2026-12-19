package app.flow.tasks.application;

import app.flow.tasks.domain.grading.FourPointGpaScale;
import app.flow.tasks.domain.grading.GpaScale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The college's GPA scale as a bean: another college plugs in its own {@link GpaScale} here. */
@Configuration
class GradingConfig {

    @Bean
    GpaScale gpaScale() {
        return new FourPointGpaScale();
    }
}
