package com.ponleu.service;

import com.ponleu.config.JobProperties;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class RetryPolicy {

    private final List<Duration> delays;

    public RetryPolicy(JobProperties properties) {
        this.delays = List.copyOf(properties.retryDelays());
    }

    public int maxAttempts() {
        return delays.size() + 1;
    }

    public List<Duration> delays() {
        return delays;
    }

    public Optional<Duration> delayAfterAttempt(int failedAttempt) {
        if (failedAttempt < 1 || failedAttempt > delays.size()) {
            return Optional.empty();
        }
        return Optional.of(delays.get(failedAttempt - 1));
    }
}
