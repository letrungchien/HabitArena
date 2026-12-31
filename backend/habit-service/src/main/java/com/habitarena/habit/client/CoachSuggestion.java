package com.habitarena.habit.client;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Câu trả lời có cấu trúc của mô hình AI. Chưa đáng tin: phải qua CoachSuggestionValidator trước khi dùng. */
public record CoachSuggestion(
        @JsonPropertyDescription("Nhận xét ngắn về 7 ngày qua, tiếng Việt, tối đa 300 ký tự")
        String summaryText,
        @JsonPropertyDescription("Mục tiêu mỗi ngày cho 7 ngày tới, số nguyên từ minTarget đến maxTarget")
        Integer suggestedTarget,
        @JsonPropertyDescription("Số ngày thực hiện mỗi tuần, số nguyên từ 1 đến 7")
        Integer suggestedDaysPerWeek,
        @JsonPropertyDescription("Lý do của đề xuất, tiếng Việt, tối đa 300 ký tự")
        String rationale
) {
}
