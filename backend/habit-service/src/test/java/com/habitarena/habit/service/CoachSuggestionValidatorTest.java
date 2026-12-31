package com.habitarena.habit.service;

import com.habitarena.habit.client.CoachStats;
import com.habitarena.habit.client.CoachSuggestion;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T065, T066: giới hạn của đề xuất. */
class CoachSuggestionValidatorTest {

    private static final CoachStats STATS = new CoachStats("phút", 30, 7, 6, 4, 27.5, 24.0, 2, 15, 45);

    @ParameterizedTest
    @CsvSource({"1, 1, 1", "2, 1, 3", "3, 2, 4", "30, 15, 45", "2147483647, 1073741824, 2147483647"})
    void targetRangeIsHalfToOneAndAHalf(int current, int min, int max) {
        assertThat(CoachSuggestionValidator.minTarget(current)).isEqualTo(min);
        assertThat(CoachSuggestionValidator.maxTarget(current)).isEqualTo(max);
    }

    @Test
    void acceptsValuesOnTheLimitsAndTrimsText() {
        String longest = "a".repeat(500);
        assertThat(CoachSuggestionValidator.validate(new CoachSuggestion("  Tốt \n", 15, 1, longest), STATS))
                .isEqualTo(new CoachSuggestion("Tốt", 15, 1, longest));
        assertThat(CoachSuggestionValidator.validate(new CoachSuggestion("a", 45, 7, "b"), STATS).suggestedTarget())
                .isEqualTo(45);
    }

    static Stream<CoachSuggestion> badSuggestions() {
        return Stream.of(
                new CoachSuggestion(null, 25, 6, "b"),
                new CoachSuggestion(" ", 25, 6, "b"),
                new CoachSuggestion("a", 25, 6, null),
                new CoachSuggestion("a", 25, 6, ""),
                new CoachSuggestion("a", null, 6, "b"),
                new CoachSuggestion("a", 25, null, "b"),
                new CoachSuggestion("a", 14, 6, "b"),
                new CoachSuggestion("a", 46, 6, "b"),
                new CoachSuggestion("a", 0, 6, "b"),
                new CoachSuggestion("a", -25, 6, "b"),
                new CoachSuggestion("a", 25, 0, "b"),
                new CoachSuggestion("a", 25, 8, "b"),
                new CoachSuggestion("a".repeat(501), 25, 6, "b"),
                new CoachSuggestion("a", 25, 6, "b".repeat(501)));
    }

    @ParameterizedTest
    @MethodSource("badSuggestions")
    void rejectsMissingOrOutOfRangeFields(CoachSuggestion suggestion) {
        assertThatThrownBy(() -> CoachSuggestionValidator.validate(suggestion, STATS))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.AI_RESPONSE_INVALID));
    }
}
