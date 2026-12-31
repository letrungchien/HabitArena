package com.habitarena.habit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Cấu hình AI Coach (habitarena.ai.* trong application.yml, giá trị lấy từ biến môi trường SPRING_AI_*).
 *
 * @param baseUrl         địa chỉ API kiểu OpenAI, gồm cả phần phiên bản, ví dụ https://api.openai.com/v1
 * @param timeout         thời gian chờ tối đa cho cả lần gọi, phải ngắn hơn response-timeout của Gateway (12s)
 * @param temperature     null = không gửi, vì một số mô hình từ chối tham số này
 * @param maxOutputTokens giới hạn token trả về, gồm cả token suy luận của mô hình có suy luận
 * @param dailyLimit      số lần phân tích tối đa của mỗi người dùng trong một ngày địa phương
 */
@ConfigurationProperties(prefix = "habitarena.ai")
public record AiProperties(String baseUrl, String apiKey, String model, Duration timeout, Double temperature,
                           int maxOutputTokens, int dailyLimit) {

    /** Còn trống hoặc còn giá trị mẫu của .env.example thì coi như chưa cấu hình, không gọi ra ngoài. */
    public boolean isConfigured() {
        return isSet(baseUrl) && isSet(apiKey) && !apiKey.startsWith("replace_with")
                && isSet(model) && !model.startsWith("placeholder");
    }

    private static boolean isSet(String value) {
        return value != null && !value.isBlank();
    }

    /** Không in API key khi record bị ghi ra log. */
    @Override
    public String toString() {
        return "AiProperties[baseUrl=" + baseUrl + ", model=" + model + ", configured=" + isConfigured() + "]";
    }
}
