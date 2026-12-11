package app.flow.feed.application;

import app.flow.feed.domain.AuthorRecommendationStrategy;
import app.flow.feed.domain.PopularAuthors;
import app.flow.feed.domain.SameGroupAuthors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Recommendation strategies are plain domain classes; registered here so they arrive as a {@code List}. */
@Configuration
class FeedConfig {

    @Bean
    AuthorRecommendationStrategy sameGroupAuthors() {
        return new SameGroupAuthors();
    }

    @Bean
    AuthorRecommendationStrategy popularAuthors() {
        return new PopularAuthors();
    }
}
