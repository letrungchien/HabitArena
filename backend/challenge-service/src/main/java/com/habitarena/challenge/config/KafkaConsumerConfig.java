package com.habitarena.challenge.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.challenge.event.InvalidEventException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;
import org.springframework.util.backoff.ExponentialBackOff;

/** Cách đọc message và xử lý lỗi chung cho mọi @KafkaListener. Phần còn lại nằm ở spring.kafka.consumer. */
@Configuration
public class KafkaConsumerConfig {

    /** Đổi JSON sang kiểu tham số của listener, không cần header kiểu dữ liệu từ producer. */
    @Bean
    RecordMessageConverter kafkaJsonConverter(ObjectMapper objectMapper) {
        return new StringJsonMessageConverter(objectMapper);
    }

    /**
     * Lỗi tạm thời (MySQL, Redis tắt) thì thử lại tới khi được, cách nhau 1 giây tăng dần tới 30 giây, vì bỏ qua là
     * mất XP. Message sai định dạng hoặc thiếu dữ liệu thì thử lại cũng vô ích nên được ghi log lỗi rồi bỏ qua ngay.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(1_000, 2);
        backOff.setMaxInterval(30_000);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(backOff);
        errorHandler.addNotRetryableExceptions(InvalidEventException.class);
        return errorHandler;
    }
}
