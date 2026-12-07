
package com.systemDesign.service;

import com.systemDesign.kafka.ClickEvent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    classes = ClickAnalyticsIntegrationTest.TestConfig.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
class ClickAnalyticsIntegrationTest {

    // Spring creates the DataSource while loading the application context,
    // so the container must be started before that happens.
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    static {
        postgres.start();
    }

    @SpringBootConfiguration
    @EnableTransactionManagement
    static class TestConfig {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            );
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        PlatformTransactionManager transactionManager(
                DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        ClickAnalyticsService clickAnalyticsService(
                JdbcTemplate jdbcTemplate) {
            return new ClickAnalyticsService(jdbcTemplate);
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    private JdbcTemplate jdbcTemplate;

    @org.springframework.beans.factory.annotation.Autowired
    private ClickAnalyticsService analyticsService;

    @BeforeEach
    void setup() {
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS url_click_events (
                event_id UUID PRIMARY KEY,
                short_code VARCHAR(64) NOT NULL,
                clicked_at TIMESTAMPTZ NOT NULL
            )
        """);

        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS url_click_counts (
                short_code VARCHAR(64) PRIMARY KEY,
                total_clicks BIGINT NOT NULL DEFAULT 0
            )
        """);

        jdbcTemplate.execute("""
            TRUNCATE TABLE url_click_events, url_click_counts
        """);
    }

    private ClickEvent newEvent() {
        return new ClickEvent(
            UUID.randomUUID().toString(),
            "abc123",
            Instant.now()
        );
    }

    private long getClickCount() {
        Long count = jdbcTemplate.queryForObject("""
            SELECT total_clicks
            FROM url_click_counts
            WHERE short_code = 'abc123'
            """, Long.class);

        return count;
    }

    @Test
    void shouldCountNewClick() {
        analyticsService.recordClick(newEvent());

        assertEquals(1L, getClickCount());
    }

    @Test
    void shouldIgnoreDuplicateEvent() {
        ClickEvent event = newEvent();

        analyticsService.recordClick(event);
        analyticsService.recordClick(event);

        assertEquals(1L, getClickCount());
    }

    @Test
    void shouldCountDifferentEvents() {
        analyticsService.recordClick(newEvent());
        analyticsService.recordClick(newEvent());

        assertEquals(2L, getClickCount());
    }

    @Test
    void shouldRollbackWhenCounterUpdateFails() {
        ClickEvent event = newEvent();

        // Force the second SQL statement to fail.
        jdbcTemplate.execute("DROP TABLE url_click_counts");

        assertThrows(
            DataAccessException.class,
            () -> analyticsService.recordClick(event)
        );

        // The first insert must also be rolled back.
        Long rows = jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM url_click_events
            WHERE event_id = ?
            """,
            Long.class,
            UUID.fromString(event.eventId())
        );

        assertEquals(0L, rows);
    }
}
