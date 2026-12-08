package com.ponleu.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.config.JobProperties;
import com.ponleu.service.RetryPolicy;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class RetryPolicyTest {

    private static final List<Duration> SCHEDULE = List.of(Duration.ofSeconds(30), Duration.ofSeconds(60), Duration.ofSeconds(90));

    private final RetryPolicy policy = new RetryPolicy(new JobProperties(true, Duration.ofSeconds(2), 8, Duration.ofMinutes(2), SCHEDULE));

    @Test
    void retriesThreeTimesAfterTheFirstAttempt() {
        assertThat(policy.maxAttempts()).isEqualTo(4);
    }

    @Test
    void waitsThirtySixtyThenNinetySeconds() {
        assertThat(policy.delayAfterAttempt(1)).contains(Duration.ofSeconds(30));
        assertThat(policy.delayAfterAttempt(2)).contains(Duration.ofSeconds(60));
        assertThat(policy.delayAfterAttempt(3)).contains(Duration.ofSeconds(90));
        assertThat(policy.delayAfterAttempt(4)).isEmpty();
    }

    @Test
    void applicationConfigurationShipsTheAgreedSchedule() throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"));
        List<Duration> configured = new Binder(ConfigurationPropertySources.from(sources))
                .bind("ponleu.jobs.retry-delays", Bindable.listOf(Duration.class))
                .get();
        assertThat(configured).isEqualTo(SCHEDULE);
    }
}
