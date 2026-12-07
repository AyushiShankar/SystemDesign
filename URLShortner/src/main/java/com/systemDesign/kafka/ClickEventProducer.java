
package com.systemDesign.kafka;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import tools.jackson.databind.json.JsonMapper;

@Service
public class ClickEventProducer {

    private static final Logger logger =
            LoggerFactory.getLogger(ClickEventProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public ClickEventProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper jsonMapper,
            @Value("${app.kafka.click-topic}") String topic) {

        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    public void publishEvent(String shortCode) {

        ClickEvent clickEvent = new ClickEvent(
                UUID.randomUUID().toString(),
                shortCode,
                Instant.now()
        );
                   String payload =
                    jsonMapper.writeValueAsString(clickEvent);

        try {
 

            kafkaTemplate.send(topic, shortCode, payload)
                    .whenComplete((result, exception) -> {

                        if (exception != null) {
                            logger.error(
                                    "Failed to publish click: {}",
                                    shortCode,
                                    exception
                            );
                        } else {
                            logger.info(
    "PRODUCER: eventId={}, shortCode={}",
    clickEvent.eventId(),
    clickEvent.shortCode()
);
                        }
                    });

        } catch (RuntimeException ex) {
            logger.error(
                    "Kafka producer failed for: {}",
                    shortCode,
                    ex
            );
        }
    }
}
