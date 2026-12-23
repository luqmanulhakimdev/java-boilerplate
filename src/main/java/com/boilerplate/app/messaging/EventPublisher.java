package com.boilerplate.app.messaging;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.boilerplate.app.observability.AppMetrics;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class EventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AppMetrics appMetrics;

    @Value("${app.kafka.enabled:true}")
    private boolean kafkaEnabled;

    public EventPublisher(@Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate,
                          AppMetrics appMetrics) {
        this.kafkaTemplate = kafkaTemplate;
        this.appMetrics = appMetrics;
    }

    public void publish(String topic, String key, Object payload) {
        if (!kafkaEnabled || kafkaTemplate == null) {
            log.debug("Kafka disabled; skipping publish topic={} key={}", topic, key);
            return;
        }

        ProducerRecord<String, Object> record = new ProducerRecord<>(topic, key, payload);
        String correlationId = MDC.get(HeaderConstants.MDC_CORRELATION_ID);
        if (correlationId != null && !correlationId.isBlank()) {
            record.headers().add(HeaderConstants.CORRELATION_ID, correlationId.getBytes(StandardCharsets.UTF_8));
        }

        kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                appMetrics.incrementKafkaEvent(topic, "produce", "failure");
                log.error("Failed to publish Kafka event topic={} key={}: {}", topic, key, ex.getMessage());
            } else {
                appMetrics.incrementKafkaEvent(topic, "produce", "success");
                log.info("Published Kafka event topic={} key={} partition={} offset={}",
                        topic,
                        key,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}
