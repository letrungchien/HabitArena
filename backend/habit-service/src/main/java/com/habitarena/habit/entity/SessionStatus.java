package com.habitarena.habit.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Trạng thái phiên bấm giờ (T003 mục 6.2): RUNNING ⇄ PAUSED khi phiên còn mở, sau đó kết thúc ở
 * COMPLETED (finish), CANCELLED (người dùng huỷ, hoặc thói quen bị tạm dừng/lưu trữ) hay EXPIRED (quá hạn).
 */
public enum SessionStatus {
    RUNNING, PAUSED, COMPLETED, EXPIRED, CANCELLED;

    /** Các trạng thái đang mở, khớp cột sinh active_lock_key trong DB. */
    public static final Set<SessionStatus> OPEN = Set.copyOf(EnumSet.of(RUNNING, PAUSED));

    public boolean isOpen() {
        return OPEN.contains(this);
    }

    public boolean canChangeTo(SessionStatus next) {
        return switch (this) {
            case RUNNING -> next != RUNNING;
            case PAUSED -> next != PAUSED;
            case COMPLETED, EXPIRED, CANCELLED -> false;
        };
    }
}
