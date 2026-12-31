package com.habitarena.habit.entity;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** T038 (TC-07): ngày địa phương quanh nửa đêm ở nhiều múi giờ, gồm giờ mùa hè và múi giờ lệch nửa giờ. */
class LocalDateResolverTest {

    @ParameterizedTest(name = "{0} tại {1} là ngày {2}")
    @CsvSource({
            // Việt Nam: 23:55, 23:59:59, 00:00, 00:05 và 06:30 sáng
            "2026-12-28T16:55:00Z, Asia/Ho_Chi_Minh, 2026-12-28",
            "2026-12-28T16:59:59Z, Asia/Ho_Chi_Minh, 2026-12-28",
            "2026-12-28T17:00:00Z, Asia/Ho_Chi_Minh, 2026-12-29",
            "2026-12-28T17:05:00Z, Asia/Ho_Chi_Minh, 2026-12-29",
            "2026-12-28T23:30:00Z, Asia/Ho_Chi_Minh, 2026-12-29",
            // Cùng một thời điểm, ba ngày khác nhau
            "2026-12-28T10:30:00Z, Pacific/Kiritimati, 2026-12-29",
            "2026-12-28T10:30:00Z, UTC, 2026-12-28",
            "2026-12-28T10:30:00Z, Pacific/Pago_Pago, 2026-12-27",
            // Lệch nửa giờ: nửa đêm Ấn Độ là 18:30Z
            "2026-12-28T18:29:59Z, Asia/Kolkata, 2026-12-28",
            "2026-12-28T18:30:00Z, Asia/Kolkata, 2026-12-29",
            // New York: nửa đêm là 05:00Z mùa đông, 04:00Z mùa hè
            "2026-01-15T04:30:00Z, America/New_York, 2026-01-14",
            "2026-07-15T04:30:00Z, America/New_York, 2026-07-15",
            // Ngày đổi giờ 08/03/2026 chỉ dài 23 giờ: từ 05:00Z tới trước 04:00Z hôm sau
            "2026-03-08T05:00:00Z, America/New_York, 2026-03-08",
            "2026-03-09T03:59:59Z, America/New_York, 2026-03-08",
            "2026-03-09T04:00:00Z, America/New_York, 2026-03-09",
            // Sang năm mới
            "2026-12-31T17:00:00Z, Asia/Ho_Chi_Minh, 2027-01-01",
    })
    void resolvesUserLocalDate(Instant instant, ZoneId timezone, LocalDate expected) {
        assertThat(LocalDateResolver.resolve(instant, timezone)).isEqualTo(expected);
    }
}
