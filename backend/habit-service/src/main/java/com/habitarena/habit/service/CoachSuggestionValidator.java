package com.habitarena.habit.service;

import com.habitarena.habit.client.CoachStats;
import com.habitarena.habit.client.CoachSuggestion;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Giới hạn mà mọi đề xuất của AI phải thoả trước khi được lưu (T065, ADR-0005). Sai một điều là bỏ cả đề xuất. */
final class CoachSuggestionValidator {

    static final int MAX_TEXT_LENGTH = 500;

    private static final Logger log = LoggerFactory.getLogger(CoachSuggestionValidator.class);

    private CoachSuggestionValidator() {
    }

    static int minTarget(int currentTarget) {
        return (int) ((currentTarget + 1L) / 2);
    }

    static int maxTarget(int currentTarget) {
        return (int) Math.min(Integer.MAX_VALUE, currentTarget * 3L / 2);
    }

    /** Trả về đề xuất đã bỏ khoảng trắng thừa. Không hợp lệ → 422 AI_RESPONSE_INVALID. */
    static CoachSuggestion validate(CoachSuggestion suggestion, CoachStats stats) {
        String summary = requireText("summaryText", suggestion.summaryText());
        String rationale = requireText("rationale", suggestion.rationale());
        int target = requireBetween("suggestedTarget", suggestion.suggestedTarget(),
                stats.minTarget(), stats.maxTarget());
        int days = requireBetween("suggestedDaysPerWeek", suggestion.suggestedDaysPerWeek(), 1, 7);
        return new CoachSuggestion(summary, target, days, rationale);
    }

    private static String requireText(String field, String value) {
        if (value == null || value.isBlank()) {
            throw invalid(field + " is missing");
        }
        String text = value.strip();
        if (text.length() > MAX_TEXT_LENGTH) {
            throw invalid(field + " is too long: " + text.length());
        }
        return text;
    }

    private static int requireBetween(String field, Integer value, int min, int max) {
        if (value == null) {
            throw invalid(field + " is missing");
        }
        if (value < min || value > max) {
            throw invalid(field + " = " + value + " is outside " + min + ".." + max);
        }
        return value;
    }

    private static BusinessException invalid(String reason) {
        log.warn("AI response rejected: {}", reason);
        return new BusinessException(ErrorCode.AI_RESPONSE_INVALID);
    }
}
