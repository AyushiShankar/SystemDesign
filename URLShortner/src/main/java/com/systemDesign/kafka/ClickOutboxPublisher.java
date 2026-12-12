package com.systemDesign.kafka;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(
        name = "app.kafka.outbox.enabled",
        havingValue = "true"
)
public class ClickOutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(ClickOutboxPublisher.class);

    private final JdbcTemplate jdbcTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final String topic;

    public ClickOutboxPublisher(
            JdbcTemplate jdbcTemplate,
            KafkaTemplate<String, String> kafkaTemplate,
            TransactionTemplate transactionTemplate,
            @Value("${app.kafka.click-topic}") String topic) {

        this.jdbcTemplate = jdbcTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTemplate = transactionTemplate;
        this.topic = topic;
    }

    @Scheduled(fixedDelay = 1000)
    public void publishPendingEvents() {

        for (int i = 0; i < 20; i++) {

            Boolean published =
                    transactionTemplate.execute(
                            status -> publishNext()
                    );

            if (!Boolean.TRUE.equals(published)) {
                break;
            }
        }
    }

    private boolean publishNext() {

        List<PendingEvent> events = jdbcTemplate.query(
                """
                SELECT event_id, short_code, payload
                FROM click_outbox
                WHERE published_at IS NULL
                  AND next_attempt_at <= NOW()
                ORDER BY next_attempt_at, created_at
                LIMIT 1
                FOR UPDATE SKIP LOCKED
                """,
                (rs, rowNum) -> new PendingEvent(
                        rs.getObject("event_id", UUID.class),
                        rs.getString("short_code"),
                        rs.getString("payload")
                )
        );

        if (events.isEmpty()) {
            return false;
        }

        PendingEvent event = events.getFirst();

        try {

            kafkaTemplate.send(
                    topic,
                    event.shortCode(),
                    event.payload()
            ).get(20, TimeUnit.SECONDS);

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Outbox publisher interrupted", ex
            );

        } catch (ExecutionException |
                 TimeoutException |
                 RuntimeException ex) {

            jdbcTemplate.update(
                    """
                    UPDATE click_outbox
                    SET attempts = attempts + 1,
                        next_attempt_at =
                            NOW() + INTERVAL '5 seconds'
                    WHERE event_id = ?
                    """,
                    event.eventId()
            );

            log.warn(
                    "OUTBOX: Publishing failed, eventId={}",
                    event.eventId(),
                    ex
            );

            return false;
        }

        jdbcTemplate.update(
                """
                UPDATE click_outbox
                SET published_at = NOW()
                WHERE event_id = ?
                """,
                event.eventId()
        );

        log.info(
                "OUTBOX: Published eventId={}",
                event.eventId()
        );

        return true;
    }

    private record PendingEvent(
            UUID eventId,
            String shortCode,
            String payload
    ) {}
}