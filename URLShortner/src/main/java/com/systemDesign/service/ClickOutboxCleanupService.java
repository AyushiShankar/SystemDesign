package com.systemDesign.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
        name = "app.kafka.outbox.enabled",
        havingValue = "true"
)
public class ClickOutboxCleanupService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ClickOutboxCleanupService.class);

    private final JdbcTemplate jdbcTemplate;

    public ClickOutboxCleanupService(
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "${app.kafka.outbox.cleanup-cron:0 0 2 * * *}")
    public void cleanupPublishedEvents() {

        int deleted = jdbcTemplate.update("""
            DELETE FROM click_outbox
            WHERE published_at IS NOT NULL
              AND published_at < NOW() - INTERVAL '7 days'
            """);

        log.info("OUTBOX CLEANUP: Deleted {} events", deleted);
    }
}