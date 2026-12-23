package com.boilerplate.app.scheduler;

import com.boilerplate.app.module.product.repository.ProductRepository;
import com.boilerplate.app.observability.AppMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ScheduledJobs {

    private final DistributedLockService lockService;
    private final ProductRepository productRepository;
    private final AppMetrics appMetrics;

    /**
     * Runs every 5 minutes to report active product inventory statistics.
     * Uses a Redis distributed lock so only one instance runs the job in a multi-replica deployment.
     */
    @Scheduled(cron = "0 */5 * * * *")
    public void inventorySummaryJob() {
        runLockedJob("inventory-summary", Duration.ofMinutes(4), () -> {
            long activeProducts = productRepository.countByDeletedAtIsNull();
            log.info("Scheduled job [inventory-summary]: activeProducts={}", activeProducts);
        });
    }

    /**
     * Example lightweight heartbeat job running every 60 seconds.
     */
    @Scheduled(fixedDelayString = "60000", initialDelayString = "30000")
    public void heartbeatJob() {
        runLockedJob("system-heartbeat", Duration.ofSeconds(50), () ->
                log.debug("Scheduled job [system-heartbeat]: system healthy at {}", Instant.now())
        );
    }

    private void runLockedJob(String jobName, Duration lockTtl, Runnable action) {
        Instant start = Instant.now();
        boolean success = true;
        try {
            lockService.executeWithLock(jobName, lockTtl, action);
        } catch (Exception ex) {
            success = false;
            log.error("Scheduled job [{}] failed", jobName, ex);
        } finally {
            appMetrics.recordScheduledJob(jobName, Duration.between(start, Instant.now()), success);
        }
    }
}
