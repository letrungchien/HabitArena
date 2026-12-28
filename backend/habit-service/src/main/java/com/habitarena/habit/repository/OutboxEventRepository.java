package com.habitarena.habit.repository;

import com.habitarena.habit.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Những eventId đã được ghi trong số các id này. */
    @Query("SELECT e.eventId FROM OutboxEvent e WHERE e.eventId IN :eventIds")
    Set<String> findExistingEventIds(@Param("eventIds") Collection<String> eventIds);
}
