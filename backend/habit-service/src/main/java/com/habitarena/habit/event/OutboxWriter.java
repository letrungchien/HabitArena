package com.habitarena.habit.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.entity.OutboxEvent;
import com.habitarena.habit.repository.OutboxEventRepository;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Ghi event vào outbox_events trong transaction đang mở, để event và dữ liệu nghiệp vụ cùng commit (ADR-0002). */
@Component
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxWriter(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(EventType type, String eventId, Long aggregateId, Instant occurredAt, Object payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(EventEnvelope.of(type, eventId, occurredAt, payload));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize event " + eventId, ex);
        }
        repository.save(new OutboxEvent(eventId, type.aggregateType(), aggregateId, type.eventName(),
                type.payloadVersion(), json, MDC.get(CorrelationIdFilter.MDC_KEY), occurredAt));
    }
}
