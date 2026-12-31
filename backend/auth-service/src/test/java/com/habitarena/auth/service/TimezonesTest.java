package com.habitarena.auth.service;

import com.habitarena.auth.exception.BusinessException;
import com.habitarena.auth.exception.ErrorCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T023: chỉ nhận mã múi giờ IANA chuẩn (US-03.2 tiêu chí 1). */
class TimezonesTest {

    @ParameterizedTest
    @CsvSource({
            "Asia/Ho_Chi_Minh, Asia/Ho_Chi_Minh",
            "Asia/Tokyo, Asia/Tokyo",
            "Europe/London, Europe/London",
            "America/New_York, America/New_York",
            "UTC, UTC",
            "'  Asia/Tokyo  ', Asia/Tokyo",
            // Tên cũ trình duyệt hay trả về, lưu theo tên chuẩn
            "Asia/Saigon, Asia/Ho_Chi_Minh"
    })
    void acceptsIanaZones(String input, String expected) {
        assertThat(Timezones.requireValid(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GMT+7", "UTC+07:00", "+07:00", "abc", "Mars/Olympus", "asia/tokyo", "Asia/Tokyo/Extra"})
    void rejectsNonIanaValues(String input) {
        assertThatThrownBy(() -> Timezones.requireValid(input))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_TIMEZONE));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlank(String input) {
        assertThatThrownBy(() -> Timezones.requireValid(input)).isInstanceOf(BusinessException.class);
    }
}
