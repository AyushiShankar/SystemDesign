package com.systemDesign.service;

import java.util.UUID;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
                            Insert into url_click_events(event_id, short_code,clicked_at) values(?,?,?) on conflict (event_id) do nothing
                        """,
                UUID.fromString(event.eventId()), event.shortCode(),
                OffsetDateTime.ofInstant(event.clickedAt(), ZoneOffset.UTC));

        if (inserted == 1) {
            jdbcTemplate.update("""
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

}
