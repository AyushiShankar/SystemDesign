
package com.systemDesign.filter;

import com.systemDesign.service.RedisTokenBucketRateLimiter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(RateLimitFilter.class);

    private final RedisTokenBucketRateLimiter rateLimiter;

    public RateLimitFilter(
            RedisTokenBucketRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected boolean shouldNotFilter(
            HttpServletRequest request) {

        return !(
            "POST".equalsIgnoreCase(request.getMethod())
            && "/shortUrl".equals(request.getServletPath())
        );
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {

        String clientId = "ip:" + request.getRemoteAddr();

        RedisTokenBucketRateLimiter.Decision decision;

        try {
            decision = rateLimiter.check(clientId);
        } catch (DataAccessException | IllegalStateException ex) {

            log.error("Rate limiter unavailable", ex);

            response.setStatus(
                    HttpStatus.SERVICE_UNAVAILABLE.value()
            );
            response.setContentType(
                    MediaType.APPLICATION_JSON_VALUE
            );
            response.getWriter().write(
                "{\"error\":\"RATE_LIMIT_UNAVAILABLE\"}"
            );
            return;
        }

        response.setHeader(
            "X-RateLimit-Remaining",
            String.valueOf(decision.remaining())
        );

        if (!decision.allowed()) {

            response.setStatus(
                    HttpStatus.TOO_MANY_REQUESTS.value()
            );

            response.setHeader(
                "Retry-After",
                String.valueOf(decision.retryAfterSeconds())
            );

            response.setContentType(
                MediaType.APPLICATION_JSON_VALUE
            );

            response.getWriter().write(
                "{\"error\":\"RATE_LIMIT_EXCEEDED\","
                + "\"message\":\"Too many requests\","
                + "\"retryAfterSeconds\":"
                + decision.retryAfterSeconds()
                + "}"
            );
            return;
        }

        chain.doFilter(request, response);
    }
}
