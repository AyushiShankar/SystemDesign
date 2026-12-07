package com.systemDesign.kafka;

import java.time.Instant;

public record ClickEvent(String eventId, String shortCode, Instant clickedAt) {
    
}
