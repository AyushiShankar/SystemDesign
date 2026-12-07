package com.systemDesign.dto;

import java.time.Instant;

public record ShortenUrlResponse(
        String shortUrl,
        String shortCode,
        Instant expireAt) {
}