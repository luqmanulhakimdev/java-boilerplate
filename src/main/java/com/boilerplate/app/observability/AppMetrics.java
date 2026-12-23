package com.boilerplate.app.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class AppMetrics {

    private final MeterRegistry meterRegistry;

    public void incrementError(String errorCode) {
        Counter.builder("app.errors.total")
                .tag("code", errorCode)
                .description("Total number of handled application errors")
                .register(meterRegistry)
                .increment();
    }

    public void incrementAuthEvent(String action, String outcome) {
        Counter.builder("app.auth.events.total")
                .tag("action", action)
                .tag("outcome", outcome)
                .description("Authentication and authorization events")
                .register(meterRegistry)
                .increment();
    }

    public void incrementProductOperation(String operation) {
        Counter.builder("app.products.operations.total")
                .tag("operation", operation)
                .description("Product CRUD operations")
                .register(meterRegistry)
                .increment();
    }

    public void incrementKafkaEvent(String topic, String direction, String outcome) {
        Counter.builder("app.kafka.events.total")
                .tag("topic", topic)
                .tag("direction", direction)
                .tag("outcome", outcome)
                .description("Kafka produced and consumed events")
                .register(meterRegistry)
                .increment();
    }

    public void recordScheduledJob(String jobName, Duration duration, boolean success) {
        Timer.builder("app.scheduler.job.duration")
                .tag("job", jobName)
                .tag("outcome", success ? "success" : "failure")
                .description("Execution duration of scheduled jobs")
                .register(meterRegistry)
                .record(duration);
    }

    public void incrementIdempotencyReplay() {
        Counter.builder("app.idempotency.replays.total")
                .description("Number of replayed idempotent responses")
                .register(meterRegistry)
                .increment();
    }
}
