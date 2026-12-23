package com.boilerplate.app.messaging;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.boilerplate.app.module.product.event.ProductEvent;
import com.boilerplate.app.observability.AppMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class ProductEventConsumer {

    private final AppMetrics appMetrics;

    @KafkaListener(topics = KafkaTopics.PRODUCT_EVENTS, groupId = "${spring.kafka.consumer.group-id}")
    public void consume(
            ProductEvent event,
            @Header(name = HeaderConstants.CORRELATION_ID, required = false) byte[] correlationIdBytes
    ) {
        if (correlationIdBytes != null) {
            MDC.put(HeaderConstants.MDC_CORRELATION_ID, new String(correlationIdBytes, StandardCharsets.UTF_8));
        }
        try {
            log.info("Consumed Kafka ProductEvent type={} productId={} sku={}",
                    event.eventType(), event.productId(), event.sku());
            appMetrics.incrementKafkaEvent(KafkaTopics.PRODUCT_EVENTS, "consume", "success");
        } catch (Exception ex) {
            appMetrics.incrementKafkaEvent(KafkaTopics.PRODUCT_EVENTS, "consume", "failure");
            log.error("Error processing ProductEvent productId={}", event.productId(), ex);
            throw ex;
        } finally {
            MDC.remove(HeaderConstants.MDC_CORRELATION_ID);
        }
    }
}
