
package com.systemDesign.kafka;

import com.systemDesign.service.ClickAnalyticsService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.jdbc.Sql;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;

import javax.sql.DataSource;
import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
                @Sql(scripts = "/db/migration/V5__create_click_outbox.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@SpringBootTest(classes = ClickPipelineIntegrationTest.TestApp.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
                "spring.flyway.enabled=false",
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.kafka.consumer.group-id=click-analytics-it",
                "spring.kafka.consumer.auto-offset-reset=earliest",
                "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                "app.kafka.click-topic=url-clicks-it",
                "app.kafka.outbox.enabled=true"
})
class ClickPipelineIntegrationTest {

        @Container
        static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

        @Container
        static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.1");

        @DynamicPropertySource
        static void configure(DynamicPropertyRegistry registry) {

                registry.add(
                                                "spring.datasource.url",
                                postgres::getJdbcUrl);
                                registry.add(
                                "spring.datasource.username",
                                postgres::getUsername);
                                registry.add(
                                "spring.datasource.password",
                                postgres::getPassword);
                                registry.add(
                                "spring.kafka.bootstrap-servers",
                                kafka::getBootstrapServers);
        }

        @Autowired
        private ClickOutboxPublisher outboxPublisher;

        @SpringBootConfiguration
        @EnableAutoConfiguration
        @EnableKafka
        @EnableScheduling
        @EnableTransactionManagement
                        @Import({
                        ClickEventProducer.class,
                        ClickEventConsumer.class,
                        ClickAnalyticsService.class,
                        ClickOutboxPublisher.class
        })
        static class TestApp {

                @Bean
                PlatformTransactionManager transactionManager(
                                DataSource dataSource) {

                        return new DataSourceTransactionManager(dataSource);
                }

                @Bean
                NewTopic clickTopic() {
                        return TopicBuilder.name("url-clicks-it")
                                        .partitions(1)
                                        .replicas(1)
                                        .build();
                }
        }

        @Autowired
        private ClickEventProducer producer;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @BeforeEach
        void setup() {

                jdbcTemplate.execute("""
                                    CREATE TABLE IF NOT EXISTS url_click_events (
                                        event_id UUID PRIMARY KEY,
                                        short_code VARCHAR(64) NOT NULL,
                                        clicked_at TIMESTAMPTZ NOT NULL
                                    )
                                """);

                jdbcTemplate.execute("""
                                    CREATE TABLE IF NOT EXISTS url_click_counts (
                                        short_code VARCHAR(64) PRIMARY KEY,
                                        total_clicks BIGINT NOT NULL DEFAULT 0
                                    )
                                """);

                jdbcTemplate.execute("""
                                    TRUNCATE TABLE url_click_events, url_click_counts
                                """);

                jdbcTemplate.update("DELETE FROM click_outbox");
        }

        @Test
        void shouldProcessKafkaClickAndUpdateDatabase() {

                String shortCode = "test123";

                // 1. Store event in Outbox
                producer.publishEvent(shortCode);

                // 2. Verify event persistence
                Long storedEvents = jdbcTemplate.queryForObject(
                                """
                                                SELECT COUNT(*)
                                                FROM click_outbox
                                                WHERE short_code = ?
                                                """,
                                Long.class,
                                shortCode);

                assertEquals(1L, storedEvents);

                // 3. Verify Kafka publishing and analytics processing
                await()
                                .atMost(Duration.ofSeconds(20))
                                .untilAsserted(() -> {

                                        Long publishedEvents = jdbcTemplate.queryForObject(
                                                                        """
                                                                        SELECT COUNT(*)
                                                                        FROM click_outbox
                                                                        WHERE short_code = ?
                                                                          AND published_at IS NOT NULL
                                                                        """,
                                                        Long.class,
                                                        shortCode);

                                        assertEquals(1L, publishedEvents);

                                        Long count = jdbcTemplate.queryForObject(
                                                        """
                                                                        SELECT COALESCE(
                                                                            (SELECT total_clicks
                                                                             FROM url_click_counts
                                                                             WHERE short_code = ?),
                                                                            0
                                                                        )
                                                                        """,
                                                        Long.class,
                                                        shortCode);

                                        assertEquals(1L, count);
                                });
        }
}
