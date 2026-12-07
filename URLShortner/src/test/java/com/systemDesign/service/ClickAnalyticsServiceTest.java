
package com.systemDesign.service;

import com.systemDesign.kafka.ClickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;

class ClickAnalyticsServiceTest {

    private JdbcTemplate jdbcTemplate;
    private ClickAnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        analyticsService = new ClickAnalyticsService(jdbcTemplate);
    }

    @Test
    void shouldIncrementCountForNewEvent() {

        when(jdbcTemplate.update(
                anyString(), any(), any(), any()
        )).thenReturn(1);

        ClickEvent event = new ClickEvent(
                UUID.randomUUID().toString(),
                "abc123",
                Instant.now()
        );

        analyticsService.recordClick(event);

        verify(jdbcTemplate).update(
                contains("INSERT INTO url_click_events"),
                eq(UUID.fromString(event.eventId())),
                eq("abc123"),
                any(Timestamp.class)
        );

        verify(jdbcTemplate).update(
                contains("INSERT INTO url_click_counts"),
                eq("abc123")
        );

        verifyNoMoreInteractions(jdbcTemplate);
    }

    @Test
    void shouldNotIncrementForDuplicateEvent() {

        when(jdbcTemplate.update(
                anyString(), any(), any(), any()
        )).thenReturn(0);

        ClickEvent event = new ClickEvent(
                UUID.randomUUID().toString(),
                "abc123",
                Instant.now()
        );

        analyticsService.recordClick(event);

        // Verify event insertion was attempted
        verify(jdbcTemplate).update(
                contains("INSERT INTO url_click_events"),
                eq(UUID.fromString(event.eventId())),
                eq("abc123"),
                any(Timestamp.class)
        );

        // No second SQL operation should occur
        verifyNoMoreInteractions(jdbcTemplate);
    }
}
