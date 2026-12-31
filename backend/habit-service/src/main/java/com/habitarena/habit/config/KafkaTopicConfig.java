package com.habitarena.habit.config;

import com.habitarena.habit.event.EventType;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin.NewTopics;

import java.util.Arrays;

/**
 * habit-service là bên phát event nên tạo topic khi khởi động (topic đã có thì giữ nguyên).
 * Message dùng key = userId: event của một người luôn vào cùng partition và giữ đúng thứ tự.
 */
@Configuration
public class KafkaTopicConfig {

    static final int PARTITIONS = 3;

    @Bean
    NewTopics habitTopics() {
        return new NewTopics(Arrays.stream(EventType.values())
                .map(type -> TopicBuilder.name(type.topic()).partitions(PARTITIONS).replicas(1).build())
                .toArray(NewTopic[]::new));
    }
}
