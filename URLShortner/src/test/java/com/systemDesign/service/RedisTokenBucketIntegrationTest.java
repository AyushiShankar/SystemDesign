
package com.systemDesign.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class RedisTokenBucketIntegrationTest {

    @SuppressWarnings("resource")
    @Container
    static GenericContainer<?> redis =
            new GenericContainer<>(
                DockerImageName.parse("redis:7.4-alpine")
            ).withExposedPorts(6379);

    static LettuceConnectionFactory connectionFactory;
    static RedisTokenBucketRateLimiter rateLimiter;

    @BeforeAll
    static void setup() {

        connectionFactory = new LettuceConnectionFactory(
            redis.getHost(),
            redis.getMappedPort(6379)
        );
        connectionFactory.afterPropertiesSet();

        StringRedisTemplate template =
                new StringRedisTemplate(connectionFactory);
        template.afterPropertiesSet();

        DefaultRedisScript<List> script =
                new DefaultRedisScript<>();

        script.setLocation(
            new ClassPathResource(
                "scripts/token-bucket.lua"
            )
        );
        script.setResultType(List.class);

        rateLimiter = new RedisTokenBucketRateLimiter(
            template, script, 10, 10, 60000L
        );
    }

    @AfterAll
    static void cleanup() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void shouldAllowOnlyTenConcurrentRequests()
            throws Exception {

        String clientId = "test:" + UUID.randomUUID();

        int totalRequests = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(totalRequests);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try {
            for (int i = 0; i < totalRequests; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return rateLimiter
                            .check(clientId)
                            .allowed();
                }));
            }

            start.countDown();

            int allowedCount = 0;

            for (Future<Boolean> future : results) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    allowedCount++;
                }
            }

            assertEquals(10, allowedCount);
            assertEquals(
                10, totalRequests - allowedCount
            );

        } finally {
            executor.shutdownNow();
        }
    }
}
