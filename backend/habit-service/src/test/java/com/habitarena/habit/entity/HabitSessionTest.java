package com.habitarena.habit.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** T035, T037: luật chuyển trạng thái và cách tính thời lượng của phiên, không cần database. */
class HabitSessionTest {

    private static final Instant START = Instant.parse("2026-12-28T02:00:00Z");

    private final HabitSession session = new HabitSession(12L, 101L, START, Duration.ofHours(4));

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "RUNNING,   PAUSED COMPLETED EXPIRED CANCELLED",
            "PAUSED,    RUNNING COMPLETED EXPIRED CANCELLED",
            "COMPLETED, ''",
            "EXPIRED,   ''",
            "CANCELLED, ''",
    })
    void allowedTransitions(SessionStatus from, String allowed) {
        for (SessionStatus next : SessionStatus.values()) {
            assertThat(from.canChangeTo(next)).as("%s -> %s", from, next)
                    .isEqualTo(java.util.List.of(allowed.split(" ")).contains(next.name()));
        }
    }

    @Test
    void newSessionRunsAndExpiresAfterMaxDuration() {
        assertThat(session.getStatus()).isEqualTo(SessionStatus.RUNNING);
        assertThat(session.getLastResumedAt()).isEqualTo(START);
        assertThat(session.getExpiresAt()).isEqualTo(Instant.parse("2026-12-28T06:00:00Z"));
        assertThat(session.isPastExpiry(session.getExpiresAt())).isFalse();
        assertThat(session.isPastExpiry(session.getExpiresAt().plusSeconds(1))).isTrue();
    }

    @Test
    void durationIsSumOfRunningSegmentsOnly() {
        // 5 lượt chạy 61s, nghỉ 1000s
        Instant now = START;
        for (int i = 1; i <= 5; i++) {
            now = now.plusSeconds(61);
            session.pause(now);
            assertThat(session.getAccumulatedSec()).isEqualTo(61 * i);
            now = now.plusSeconds(1000);
            assertThat(session.elapsedSec(now)).isEqualTo(61 * i);
            session.resume(now);
        }
        now = now.plusSeconds(10);
        assertThat(session.elapsedSec(now)).isEqualTo(315);
        assertThat(session.getAccumulatedSec()).isEqualTo(305);

        session.finish(now);
        assertThat(session.getAccumulatedSec()).isEqualTo(315);
        assertThat(session.getEndedAt()).isEqualTo(now);
        assertThat(session.elapsedSec(now.plusSeconds(500))).isEqualTo(315);
    }

    @Test
    void finishWhilePausedDoesNotCountTheBreak() {
        session.pause(START.plusSeconds(60));
        session.finish(START.plusSeconds(600));
        assertThat(session.getAccumulatedSec()).isEqualTo(60);
    }

    @Test
    void cancelAndExpireDoNotCountTheRunningSegment() {
        session.pause(START.plusSeconds(60));
        session.resume(START.plusSeconds(90));
        session.expire();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.EXPIRED);
        assertThat(session.getAccumulatedSec()).isEqualTo(60);
        assertThat(session.getEndedAt()).isEqualTo(session.getExpiresAt());

        HabitSession cancelled = new HabitSession(12L, 101L, START, Duration.ofHours(4));
        cancelled.cancel(START.plusSeconds(45));
        assertThat(cancelled.elapsedSec(START.plusSeconds(100))).isZero();
    }

    @Test
    void clockMovingBackwardsNeverReducesDuration() {
        session.pause(START.minusSeconds(5));
        assertThat(session.getAccumulatedSec()).isZero();
    }
}
