package com.habitarena.habit.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ngày trong tuần của lịch lặp (openapi DayOfWeek). Lưu DB dạng bitmask:
 * MON=1, TUE=2, WED=4, THU=8, FRI=16, SAT=32, SUN=64 (127 = mỗi ngày).
 * Thứ tự khai báo quyết định giá trị bit, không được đổi.
 */
public enum Weekday {
    MON, TUE, WED, THU, FRI, SAT, SUN;

    public int bit() {
        return 1 << ordinal();
    }

    public static Weekday of(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return values()[day.getValue() - 1];
    }

    public static int toMask(Collection<Weekday> days) {
        int mask = 0;
        for (Weekday day : days) {
            mask |= day.bit();
        }
        return mask;
    }

    /** Các ngày theo đúng thứ tự thứ Hai → Chủ nhật. */
    public static Set<Weekday> fromMask(int mask) {
        Set<Weekday> days = EnumSet.noneOf(Weekday.class);
        for (Weekday day : values()) {
            if ((mask & day.bit()) != 0) {
                days.add(day);
            }
        }
        return days;
    }
}
