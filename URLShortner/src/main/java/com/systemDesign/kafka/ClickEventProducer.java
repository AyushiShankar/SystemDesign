package com.systemDesign.kafka;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import tools.jackson.databind.json.JsonMapper;

@Service
public class ClickEventProducer {

    private static final Logger log =
            LoggerFactory.getLogger(ClickEventProducer.class);

    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;

    public ClickEventProducer(
            JdbcTemplate jdbcTemplate,
            JsonMapper jsonMapper) {

        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
    }

    public void publishEvent(String shortCode) {

        ClickEvent event = new ClickEvent(
                UUID.randomUUID().toString(),
                shortCode,
                Instant.now()
        );

        try {

            String payload =
                    jsonMapper.writeValueAsString(event);

            jdbcTemplate.update(
                    """
                    INSERT INTO click_outbox
                        (event_id, short_code, payload)
                    VALUES (?, ?, ?)
                    """,
                    UUID.fromString(event.eventId()),
                    event.shortCode(),
                    payload
            );

            log.info(
                    "OUTBOX: Event stored, eventId={}, shortCode={}",
                    event.eventId(),
                    shortCode
            );

        } catch (RuntimeException ex) {

            log.error(
                    "Failed to persist click event: {}",
                    event.eventId(),
                    ex
            );
        }
    }
}