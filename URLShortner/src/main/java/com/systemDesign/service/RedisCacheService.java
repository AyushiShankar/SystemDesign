package com.systemDesign.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;

import java.time.Duration;

import org.slf4j.*;

@Service 
public class RedisCacheService {

    private static final Logger logger =
            LoggerFactory.getLogger(RedisCacheService.class);

    private final StringRedisTemplate redisTemplate;

    public RedisCacheService(StringRedisTemplate redisTemplate){
        this.redisTemplate= redisTemplate;
    }

    @CircuitBreaker(name="redisCahche", fallbackMethod = "getFallBack")
    public String get(String Key){
        return redisTemplate.opsForValue().get(Key);

    }

    @CircuitBreaker(name="redisCache",fallbackMethod = "putFallBack")
    public void put(String key, String value, Duration ttl){
        redisTemplate.opsForValue().set(key, value, ttl);
    }

     private String getFallBack(String key, Exception ex) {
        logger.warn("Redis read unavailable for {}: {}",
                key, ex.getMessage());

        return null;
    }
    private void putFallBack(
            String key,
            String value,
            Duration ttl,
            Exception ex) {

        logger.warn("Redis write unavailable for {}: {}",
                key, ex.getMessage());
    }

    
}
