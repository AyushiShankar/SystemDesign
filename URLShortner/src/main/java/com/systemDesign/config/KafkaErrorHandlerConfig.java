package com.systemDesign.config;

import org.apache.kafka.common.TopicPartition;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class KafkaErrorHandlerConfig {

    @Bean
    public DefaultErrorHandler KafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, exception) -> {
                    return new TopicPartition(record.topic() + ".DLT", record.partition());
                });

        recoverer.setFailIfSendResultIsError(true);
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);

        backOff.setInitialInterval(1000L);

        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(4000L);

        return new DefaultErrorHandler(recoverer, backOff);
    }

}
