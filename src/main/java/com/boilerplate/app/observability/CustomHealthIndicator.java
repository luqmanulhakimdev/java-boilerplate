package com.boilerplate.app.observability;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component("applicationReadiness")
public class CustomHealthIndicator implements HealthIndicator {

    private final Instant startedAt = Instant.now();

    @Override
    public Health health() {
        return Health.up()
                .withDetail("startedAt", startedAt.toString())
                .withDetail("javaVersion", System.getProperty("java.version"))
                .withDetail("virtualThreadsEnabled", true)
                .build();
    }
}
