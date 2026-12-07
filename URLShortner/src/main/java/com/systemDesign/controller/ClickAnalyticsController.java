package com.systemDesign.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class ClickAnalyticsController {

    private final JdbcTemplate jdbcTemplate;

    public ClickAnalyticsController(
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record ClickStatsResponse(
            String shortCode,
            Long totalClicks) {
    }

    @GetMapping("/{shortCode}")
    public ClickStatsResponse statsResponse(@PathVariable String shortCode) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COALESCE(
                    (SELECT total_clicks
                     FROM url_click_counts
                     WHERE short_code = ?),
                    0
                )
                """,
                Long.class,
                shortCode);

        return new ClickStatsResponse(shortCode, count);

    }

}
