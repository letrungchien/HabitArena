package com.habitarena.habit.config;

import com.habitarena.habit.KafkaContainerConfig;
import com.habitarena.habit.support.MockDatabaseServices;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** T044: tạo topic và gửi message với cấu hình thật trên Kafka thật. Không có Docker thì tự bỏ qua. */
@SpringBootTest(properties = "spring.kafka.admin.auto-create=true")
@Import(KafkaContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@MockDatabaseServices
class KafkaTopicIntegrationTest {

    private static final String CHECK_IN_TOPIC = "habit.checkin.completed.v1";

    @Autowired
    private KafkaAdmin admin;
    @Autowired
    private KafkaTemplate<String, String> template;

    @Test
    void createsBothTopicsOnStartup() {
        assertThat(admin.describeTopics(CHECK_IN_TOPIC, "habit.streak.at_risk.v1").values())
                .hasSize(2)
                .allSatisfy(topic -> assertThat(topic.partitions()).hasSize(KafkaTopicConfig.PARTITIONS));
    }

    @Test
    void sendsMessagesOfOneUserToOnePartitionInOrder() throws Exception {
        for (String value : List.of("{\"n\":1}", "{\"n\":2}", "{\"n\":3}")) {
            template.send(CHECK_IN_TOPIC, "101", value).get(20, TimeUnit.SECONDS);
        }
        try (Consumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(CHECK_IN_TOPIC));
            List<ConsumerRecord<String, String>> records = new ArrayList<>();
            for (int i = 0; i < 30 && records.size() < 3; i++) {
                consumer.poll(Duration.ofSeconds(1)).forEach(records::add);
            }
            assertThat(records).extracting(ConsumerRecord::value)
                    .containsExactly("{\"n\":1}", "{\"n\":2}", "{\"n\":3}");
            assertThat(records).extracting(ConsumerRecord::partition).containsOnly(records.get(0).partition());
        }
    }

    private Object bootstrapServers() {
        return template.getProducerFactory().getConfigurationProperties().get("bootstrap.servers");
    }
}
