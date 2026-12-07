
package com.systemDesign.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

@Service
public class RedisTokenBucketRateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final RedisScript<List> script;

    private final int capacity;
    private final int refillTokens;
    private final long refillPeriodMs;

    public RedisTokenBucketRateLimiter(
            StringRedisTemplate redisTemplate,
            @Qualifier("tokenBucketScript") RedisScript<List> script,
            @Value("${app.rate-limit.capacity:10}") int capacity,
            @Value("${app.rate-limit.refill-tokens:10}") int refillTokens,
            @Value("${app.rate-limit.refill-period-ms:60000}")
                long refillPeriodMs) {

        if (capacity <= 0 || refillTokens <= 0
                || refillPeriodMs <= 0) {
            throw new IllegalArgumentException(
                "Invalid rate limit configuration"
            );
        }

        this.redisTemplate = redisTemplate;
        this.script = script;
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillPeriodMs = refillPeriodMs;
    }

    public Decision check(String clientId) {

        String key = "rl:shorturl:v1:" + clientId;

        List<?> result = redisTemplate.execute(
                script,
                List.of(key),
                String.valueOf(capacity),
                String.valueOf(refillTokens),
                String.valueOf(refillPeriodMs)
        );

        if (result == null || result.size() != 3) {
            throw new IllegalStateException(
                "Invalid response from Redis rate limiter"
            );
        }

        boolean allowed =
                ((Number) result.get(0)).longValue() == 1;

        long retryMs =
                ((Number) result.get(1)).longValue();

        long remaining =
                ((Number) result.get(2)).longValue();

        long retryAfterSeconds = allowed
                ? 0
                : Math.max(1, (retryMs + 999) / 1000);

        return new Decision(
                allowed,
                remaining,
                retryAfterSeconds
        );
    }

    public record Decision(
            boolean allowed,
            long remaining,
            long retryAfterSeconds
    ) {}
}
