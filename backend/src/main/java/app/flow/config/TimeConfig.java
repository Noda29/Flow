package app.flow.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Single source of "now" and of the college time zone, so tests can substitute both. */
@Configuration
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Zone used to turn local dates ("today", "this week") into instants; from {@code flow.timezone}. */
    @Bean
    ZoneId collegeZone(@Value("${flow.timezone}") String timezone) {
        return ZoneId.of(timezone);
    }
}
