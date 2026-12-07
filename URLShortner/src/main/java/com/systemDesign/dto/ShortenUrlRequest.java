package com.systemDesign.dto;

import java.time.Instant;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShortenUrlRequest(

    @NotBlank(message="Original Url is missing")
    @Size(max=2048, message = "URL is too long")
    String originalUrl,

    @Future(message="Expiration must be in future")
    Instant expiresAt
){}
