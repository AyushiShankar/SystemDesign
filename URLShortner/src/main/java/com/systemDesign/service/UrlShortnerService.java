
package com.systemDesign.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.util.*;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.systemDesign.dto.ShortenUrlRequest;
import com.systemDesign.dto.ShortenUrlResponse;
import com.systemDesign.entity.UrlEntity;
import com.systemDesign.repository.UrlRepository;
import com.systemDesign.validation.UrlDestinationValidator;

@Service
public class UrlShortnerService {

    private static final Logger log = LoggerFactory.getLogger(UrlShortnerService.class);

    private final UrlRepository urlRepository;
    private final String baseUrl;
    private final ShortCodeGenerator shortCodeGenerator;
    private final StringRedisTemplate stringRedisTemplate;
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private final UrlDestinationValidator urlDestinationValidator;
    private static final int MAX_ATTEMPTS = 5;
    private final JdbcTemplate jdbcTemplate;
    private static final String SHORT_CODE_CONSTRAINT = "ukr1kq5wu6ai5mxg680f1tnl28m";

    private final TransactionTemplate transactionTemplate;

    public UrlShortnerService(
            UrlRepository urlRepository,
            @Value("${app.base-url:http://localhost:8080}") String baseUrl,
            ShortCodeGenerator shortCodeGenerator,
            StringRedisTemplate stringRedisTemplate,
            UrlDestinationValidator urlDestinationValidator, TransactionTemplate transactionTemplate,
            PlatformTransactionManager transactionManager, JdbcTemplate jdbcTemplate) {

        this.urlRepository = urlRepository;
        this.baseUrl = baseUrl;
        this.shortCodeGenerator = shortCodeGenerator;
        this.stringRedisTemplate = stringRedisTemplate;
        this.urlDestinationValidator = urlDestinationValidator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.jdbcTemplate = jdbcTemplate;
    }

    public ShortenUrlResponse shorten(ShortenUrlRequest request) {

        String originalUrl = urlDestinationValidator
                .validate(request.originalUrl())
                .toString();

        Instant expiresAt = request.expiresAt();

        if (expiresAt != null &&
                !expiresAt.isAfter(Instant.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expiration must be in the future");
        }

        String requestKey = generateRequestKey(originalUrl, expiresAt);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {
                ShortenUrlResponse response = transactionTemplate.execute(status -> createOrReuse(
                        requestKey,
                        originalUrl,
                        expiresAt));

                if (response == null) {
                    throw new IllegalStateException(
                            "URL creation returned null");
                }

                return response;

            } catch (DataIntegrityViolationException ex) {

                // Only retry short-code collisions
                // using your existing helper.
                if (!isShortCodeCollision(ex)) {
                    throw ex;
                }

                log.warn(
                        "Short-code collision, attempt {}/{}",
                        attempt,
                        MAX_ATTEMPTS);
            }
        }

        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Unable to create a unique short URL");
    }

    private ShortenUrlResponse createOrReuse(
            String requestKey,
            String originalUrl,
            Instant expiresAt) {

        // 1. Ensure the coordination row exists
        jdbcTemplate.update("""
                INSERT INTO url_reuse_keys (request_key)
                VALUES (?)
                ON CONFLICT (request_key) DO NOTHING
                """,
                requestKey);

        // 2. Lock the key for this transaction
        Long currentUrlId = jdbcTemplate.queryForObject("""
                SELECT current_url_id
                FROM url_reuse_keys
                WHERE request_key = ?
                FOR UPDATE
                """,
                Long.class,
                requestKey);

        // 3. Reuse the current URL if still valid
        if (currentUrlId != null) {
            Optional<UrlEntity> current = urlRepository.findById(currentUrlId);

            if (current.isPresent() &&
                    canReuse(current.get(), expiresAt)) {

                return toResponse(current.get());
            }
        }

        // 4. Optionally reuse a URL created before
        // the reuse-key table was introduced.
        Optional<UrlEntity> legacy = urlRepository.findFirstByOriginalUrlOrderByIdDesc(
                originalUrl);

        if (legacy.isPresent() &&
                canReuse(legacy.get(), expiresAt)) {

            UrlEntity entity = legacy.get();

            jdbcTemplate.update("""
                    UPDATE url_reuse_keys
                    SET current_url_id = ?
                    WHERE request_key = ?
                    """,
                    entity.getId(),
                    requestKey);

            return toResponse(entity);
        }

        // 5. Create a new shortened URL
        String code = shortCodeGenerator.generate();

        UrlEntity entity = new UrlEntity();
        entity.setOriginalUrl(originalUrl);
        entity.setShortCode(code);
        entity.setExpiresAt(expiresAt);
        entity.setActive(true);

        UrlEntity saved = urlRepository.saveAndFlush(entity);

        // 6. Associate the reuse key with the new URL
        jdbcTemplate.update("""
                UPDATE url_reuse_keys
                SET current_url_id = ?
                WHERE request_key = ?
                """,
                saved.getId(),
                requestKey);

        return toResponse(saved);
    }

    private boolean canReuse(
            UrlEntity entity,
            Instant requestedExpiry) {

        return entity.isActive()
                && (entity.getExpiresAt() == null
                        || entity.getExpiresAt().isAfter(Instant.now()))
                && Objects.equals(
                        entity.getExpiresAt(),
                        requestedExpiry);
    }

    private ShortenUrlResponse toResponse(UrlEntity entity) {

        return new ShortenUrlResponse(
                entity.getShortCode(),
                baseUrl + "/" + entity.getShortCode(),
                entity.getExpiresAt());
    }

    public String resolve(String shortCode) {

        String cacheKey = "short:" + shortCode;

        try {
            String cachedUrl = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cachedUrl != null) {
                log.info("Redis CACHE HIT: {}", shortCode);
                return cachedUrl;
            }
        } catch (DataAccessException ex) {
            log.warn("Redis read failed; using PostgreSQL", ex);
        }

        log.info("Redis CACHE MISS: {}", shortCode);

        UrlEntity urlEntity = urlRepository.findByShortCode(shortCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Short Url not found"));

        Instant now = Instant.now();
        Instant expiresAt = urlEntity.getExpiresAt();

        if (!urlEntity.isActive()) {
            throw new ResponseStatusException(HttpStatus.GONE, "Short Url is inactive");
        }
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Short URL has expired");
        }

        Duration ttl = CACHE_TTL;
        if (expiresAt != null) {
            Duration remaining = Duration.between(now, expiresAt);

            if (remaining.compareTo(ttl) < 0) {
                ttl = remaining;
            }
        }

        String originalUrl = urlEntity.getOriginalUrl();

        if (ttl.compareTo(Duration.ZERO) > 0) {
            try {
                stringRedisTemplate.opsForValue().set(
                        cacheKey,
                        originalUrl,
                        ttl);
            } catch (DataAccessException ex) {
                log.warn("Redis write failed; redirect continues", ex);
            }
        }

        return originalUrl;
    }

    private boolean isShortCodeCollision(Throwable error) {
        while (error != null) {
            if (error instanceof org.hibernate.exception.ConstraintViolationException ex) {

                String name = ex.getConstraintName();

                if ("tiny_urls_short_code_key".equalsIgnoreCase(name)
                        || "ukr1kq5wu6ai5mxg680f1tnl28m"
                                .equalsIgnoreCase(name)) {
                    return true;
                }
            }
            error = error.getCause();
        }
        return false;
    }

    private String generateRequestKey(
            String originalUrl,
            Instant expiresAt) {

        String input = originalUrl + "\u0000"
                + (expiresAt == null
                        ? "NULL"
                        : expiresAt.toString());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    input.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable", ex);
        }
    }

}
