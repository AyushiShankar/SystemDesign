
package com.systemDesign.service;

import com.systemDesign.dto.ShortenUrlRequest;
import com.systemDesign.entity.UrlEntity;
import com.systemDesign.repository.UrlRepository;

import org.junit.jupiter.api.BeforeEach;
import com.systemDesign.UrlShortnerApplication;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers
@SpringBootTest(classes = UrlShortnerApplication.class, properties = {
                "spring.flyway.enabled=false",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.kafka.listener.auto-startup=false",
                "spring.kafka.admin.auto-create=false"
})
@Sql(scripts = "/db/migration/V4__create_url_reuse_keys.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ShortCodeCollisionIntegrationTest {

        static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
        @Autowired
        private JdbcTemplate jdbcTemplate;

        static {
                postgres.start();
        }

        @DynamicPropertySource
        static void configure(DynamicPropertyRegistry registry) {
                registry.add("spring.datasource.url",
                                postgres::getJdbcUrl);
                registry.add("spring.datasource.username",
                                postgres::getUsername);
                registry.add("spring.datasource.password",
                                postgres::getPassword);
        }

        @Autowired
        private UrlShortnerService urlShortnerService;

        @Autowired
        private UrlRepository urlRepository;

        @MockitoBean
        private ShortCodeGenerator shortCodeGenerator;

        @BeforeEach
        void setUp() {
                jdbcTemplate.update("DELETE FROM url_reuse_keys");

                urlRepository.deleteAllInBatch();

                reset(shortCodeGenerator);
        }

        private void insertExistingCode(String code) {
                UrlEntity entity = new UrlEntity();

                entity.setShortCode(code);
                entity.setOriginalUrl("https://example.com");
                entity.setActive(true);

                urlRepository.saveAndFlush(entity);
        }

        @Test
        void shouldRetryAfterCollision() {

                insertExistingCode("TAKEN001");

                when(shortCodeGenerator.generate())
                                .thenReturn("TAKEN001", "FREE0001");

                var result = urlShortnerService.shorten(
                                new ShortenUrlRequest(
                                                "https://github.com",
                                                null));

                assertNotNull(result);

                assertTrue(
                                urlRepository.existsByShortCode("FREE0001"));

                assertEquals(2L, urlRepository.count());

                verify(shortCodeGenerator, times(2))
                                .generate();
        }

        @Test
        void shouldStopAfterFiveCollisions() {

                insertExistingCode("TAKEN002");

                when(shortCodeGenerator.generate())
                                .thenReturn("TAKEN002");

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> urlShortnerService.shorten(
                                                new ShortenUrlRequest(
                                                                "https://github.com",
                                                                null)));

                assertEquals(
                                HttpStatus.SERVICE_UNAVAILABLE,
                                exception.getStatusCode());

                verify(shortCodeGenerator, times(5))
                                .generate();

                assertEquals(1L, urlRepository.count());
        }
}
