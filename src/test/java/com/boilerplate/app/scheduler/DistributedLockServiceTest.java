package com.boilerplate.app.scheduler;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class DistributedLockServiceTest {

    @Test
    void shouldExecuteAndReleaseLocalLockWhenRedisIsNotConfigured() {
        DistributedLockService lockService = new DistributedLockService(null);
        AtomicInteger counter = new AtomicInteger(0);

        boolean firstRun = lockService.executeWithLock("test-job", Duration.ofSeconds(10), counter::incrementAndGet);
        boolean secondRun = lockService.executeWithLock("test-job", Duration.ofSeconds(10), counter::incrementAndGet);

        assertThat(firstRun).isTrue();
        assertThat(secondRun).isTrue();
        assertThat(counter.get()).isEqualTo(2);
    }
}
