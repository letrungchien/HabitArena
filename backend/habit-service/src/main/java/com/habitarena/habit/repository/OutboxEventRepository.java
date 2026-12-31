package com.habitarena.habit.repository;

import com.habitarena.habit.entity.OutboxEvent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Những eventId đã được ghi trong số các id này. */
    @Query("SELECT e.eventId FROM OutboxEvent e WHERE e.eventId IN :eventIds")
    Set<String> findExistingEventIds(@Param("eventIds") Collection<String> eventIds);

    @Query("SELECT e FROM OutboxEvent e WHERE e.status = OutboxStatus.NEW ORDER BY e.createdAt, e.id")
    List<OutboxEvent> findPending(Limit limit);

    @Modifying
    @Transactional
    @Query("UPDATE OutboxEvent e SET e.status = OutboxStatus.PUBLISHED, e.publishedAt = :now WHERE e.id = :id")
    void markPublished(@Param("id") Long id, @Param("now") Instant now);

    @Modifying
    @Transactional
    @Query("UPDATE OutboxEvent e SET e.retryCount = e.retryCount + 1 WHERE e.id = :id")
    void recordRetry(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query("UPDATE OutboxEvent e SET e.status = OutboxStatus.FAILED WHERE e.id = :id")
    void markFailed(@Param("id") Long id);

    /** Lọc theo createdAt để dùng được chỉ mục (status, created_at). */
    @Modifying
    @Transactional
    @Query("DELETE FROM OutboxEvent e WHERE e.status = OutboxStatus.PUBLISHED AND e.createdAt < :before")
    int deletePublishedBefore(@Param("before") Instant before);
}
