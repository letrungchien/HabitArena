package com.habitarena.challenge.entity;

/** UPCOMING → ACTIVE → COMPLETED theo ngày; host hủy thì thành CANCELLED. Hai trạng thái sau là trạng thái cuối. */
public enum ChallengeStatus {
    UPCOMING, ACTIVE, COMPLETED, CANCELLED;

    public boolean isClosed() {
        return this == COMPLETED || this == CANCELLED;
    }
}
