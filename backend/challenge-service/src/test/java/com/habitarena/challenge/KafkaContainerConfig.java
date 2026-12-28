package com.habitarena.challenge;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;

/** Kafka thật chạy trong Docker cho test (cùng image với docker-compose). */
@TestConfiguration(proxyBeanMethods = false)
public class KafkaContainerConfig {

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer("apache/kafka:3.9.0") {
            /** Bản 3.9.0 từ chối listener controller ở 0.0.0.0 (KAFKA-18281, sửa ở 3.9.1) nên bỏ trống host. */
            @Override
            protected void configure() {
                super.configure();
                withEnv("KAFKA_LISTENERS", getEnvMap().get("KAFKA_LISTENERS").replace("0.0.0.0", ""));
            }
        };
    }
}
