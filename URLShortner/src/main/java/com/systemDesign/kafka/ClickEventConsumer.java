
package com.systemDesign.kafka;

import com.systemDesign.service.ClickAnalyticsService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ClickEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ClickEventConsumer.class);

    private final ClickAnalyticsService analyticsService;
    private final JsonMapper jsonMapper;

    public ClickEventConsumer(
            ClickAnalyticsService analyticsService,
            JsonMapper jsonMapper) {

        this.analyticsService = analyticsService;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "${app.kafka.click-topic}", groupId = "url-shortener-analytics")
    public void consume(String payload) {

        log.info("Kafka message received: {}", payload);

        ClickEvent event = jsonMapper.readValue(
                payload,
                ClickEvent.class);

        log.info(
                "CONSUMER: eventId={}, shortCode={}",
                event.eventId(),
                event.shortCode());

        analyticsService.recordClick(event);

        log.info("Click successfully saved: {}",
                event.shortCode());
    }
}
