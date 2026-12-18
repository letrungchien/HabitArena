package com.habitarena.habit.entity;

/**
 * Trạng thái thói quen (US-04.4): ACTIVE ⇄ PAUSED, ACTIVE|PAUSED → ARCHIVED. ARCHIVED là trạng thái cuối.
 */
public enum HabitStatus {
    ACTIVE, PAUSED, ARCHIVED;

    public boolean canChangeTo(HabitStatus next) {
        return switch (this) {
            case ACTIVE -> next == PAUSED || next == ARCHIVED;
            case PAUSED -> next == ACTIVE || next == ARCHIVED;
            case ARCHIVED -> false;
        };
    }
}
