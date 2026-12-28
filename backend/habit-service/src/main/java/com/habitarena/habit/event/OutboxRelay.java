package com.habitarena.habit.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.entity.OutboxEvent;
import com.habitarena.habit.repository.OutboxEventRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.RetriableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Gửi event trong outbox_events lên Kafka (ADR-0002). Đánh dấu PUBLISHED sau khi Kafka xác nhận, nên service tắt
 * giữa chừng thì event được gửi lại chứ không mất. Consumer phải bỏ qua eventId đã xử lý.
 */
@Component
public class OutboxRelay {

    static final int BATCH_SIZE = 100;
    static final int MAX_RETRIES = 10;
    private static final Duration RETENTION = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxRelay(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                       ObjectMapper objectMapper, Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** Gửi lần lượt một lô, cũ trước. Trả về số event đã gửi. */
    public int publishPending() {
        List<OutboxEvent> events = repository.findPending(Limit.of(BATCH_SIZE));
        int published = 0;
        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(toRecord(event)).get();
            } catch (InterruptedException ex) {
                // Service đang tắt: để NEW, lần khởi động sau gửi lại
                Thread.currentThread().interrupt();
                return published;
            } catch (ExecutionException | JsonProcessingException | RuntimeException ex) {
                if (isKafkaUnavailable(ex)) {
                    // Các event sau cũng sẽ lỗi, và gửi vượt lên trước thì sai thứ tự
                    repository.recordRetry(event.getId());
                    log.warn("Kafka unavailable, {} outbox event(s) in this batch wait for the next run: {}",
                            events.size() - published, ex.getMessage());
                    return published;
                }
                recordRejected(event, ex);
                continue;
            }
            repository.markPublished(event.getId(), clock.instant());
            published++;
        }
        return published;
    }

    /** Xoá event đã gửi quá 30 ngày. Event FAILED được giữ lại để xem thủ công. */
    public int deleteOldPublished() {
        return repository.deletePublishedBefore(clock.instant().minus(RETENTION));
    }

    /** Key là userId để event của một người luôn vào cùng partition. */
    private ProducerRecord<String, String> toRecord(OutboxEvent event) throws JsonProcessingException {
        String json = event.getPayloadJson();
        String userId = objectMapper.readTree(json).at("/payload/userId").asText();
        ProducerRecord<String, String> message =
                new ProducerRecord<>(EventType.of(event.getEventType()).topic(), userId, json);
        if (event.getCorrelationId() != null) {
            message.headers().add(CorrelationIdFilter.HEADER,
                    event.getCorrelationId().getBytes(StandardCharsets.UTF_8));
        }
        return message;
    }

    private void recordRejected(OutboxEvent event, Exception ex) {
        if (event.getRetryCount() >= MAX_RETRIES) {
            repository.markFailed(event.getId());
            log.error("Outbox event {} failed after {} retries, needs manual check",
                    event.getEventId(), MAX_RETRIES, ex);
        } else {
            repository.recordRetry(event.getId());
            log.warn("Outbox event {} was not published: {}", event.getEventId(), ex.getMessage());
        }
    }

    /** Kafka tắt hoặc mất mạng, khác với lỗi của riêng message (ví dụ quá lớn). */
    private static boolean isKafkaUnavailable(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof RetriableException) {
                return true;
            }
        }
        return false;
    }
}
