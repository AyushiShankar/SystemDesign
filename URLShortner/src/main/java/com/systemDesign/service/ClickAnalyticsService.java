package com.systemDesign.service;

import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.systemDesign.kafka.ClickEvent;

@Service
public class ClickAnalyticsService {

    private final JdbcTemplate jdbcTemplate;

    public ClickAnalyticsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void recordClick(ClickEvent event) {

        int inserted = jdbcTemplate.update(
                """
            INSERT INTO url_click_events
                                                (event_id, short_code, clicked_at)
            VALUES (?, ?, ?)
            ON CONFLICT (event_id) DO NOTHING
            """,
                UUID.fromString(event.eventId()),
                event.shortCode(),
                Timestamp.from(event.clickedAt()));

        if (inserted == 0) {
            return;
        }
        jdbcTemplate.update(
                """
                    INSERT INTO url_click_counts
                        (short_code, total_clicks)
                    VALUES (?, 1)
                    ON CONFLICT (short_code)
                    DO UPDATE SET total_clicks =
                        url_click_counts.total_clicks + 1
                    """,
                    event.shortCode());
    }
}
