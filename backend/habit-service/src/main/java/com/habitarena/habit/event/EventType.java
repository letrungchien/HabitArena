package com.habitarena.habit.event;

/** Các event habit-service phát ra. Đổi hoặc xoá trường của payload thì tăng version và tạo topic mới. */
public enum EventType {

    CHECK_IN_COMPLETED("CheckInCompleted", "v1", "habit.checkin.completed.v1", "HABIT_CHECK_IN"),
    STREAK_AT_RISK("StreakAtRiskReminder", "v1", "habit.streak.at_risk.v1", "STREAK_REMINDER");

    private final String eventName;
    private final String payloadVersion;
    private final String topic;
    private final String aggregateType;

    EventType(String eventName, String payloadVersion, String topic, String aggregateType) {
        this.eventName = eventName;
        this.payloadVersion = payloadVersion;
        this.topic = topic;
        this.aggregateType = aggregateType;
    }

    /** Tìm theo tên lưu trong outbox_events.event_type. */
    public static EventType of(String eventName) {
        for (EventType type : values()) {
            if (type.eventName.equals(eventName)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown event type " + eventName);
    }

    public String eventName() {
        return eventName;
    }

    public String payloadVersion() {
        return payloadVersion;
    }

    public String topic() {
        return topic;
    }

    public String aggregateType() {
        return aggregateType;
    }
}
