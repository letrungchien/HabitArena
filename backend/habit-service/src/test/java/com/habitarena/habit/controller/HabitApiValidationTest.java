package com.habitarena.habit.controller;

import com.habitarena.habit.service.HabitService;
import com.habitarena.habit.support.MockDatabaseServices;
import com.habitarena.habit.support.TestJwt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T027: kiểm tra dữ liệu nhập của API thói quen ở tầng web (không cần MySQL).
 * Dữ liệu sai trả 400 VALIDATION_ERROR kèm đúng tên trường và không chạm tới service.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@MockDatabaseServices
class HabitApiValidationTest {

    private static final String HABITS = "/api/v1/habits";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HabitService habitService;

    @Test
    void validBodyReachesService() throws Exception {
        send(post(HABITS), body(Map.of())).andExpect(status().isCreated());
        verify(habitService).create(any());
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = '|', value = {
            "title       | null",
            "title       | '\"   \"'",
            "categoryId  | null",
            "categoryId  | '\"abc\"'",
            "unit        | null",
            "unit        | '\"\"'",
            "targetValue | null",
            "targetValue | 0",
            "targetValue | -5",
            "targetValue | 30.5",
            "targetValue | '\"nhiều\"'",
            "schedule    | null",
    })
    void invalidHabitFieldReturns400WithFieldName(String field, String jsonValue) throws Exception {
        expectFieldError(send(post(HABITS), body(Map.of(field, jsonValue))), field);
        expectFieldError(send(put(HABITS + "/1"), body(Map.of(field, jsonValue))), field);
        verifyNoInteractions(habitService);
    }

    @ParameterizedTest(name = "schedule.{0} = {1}")
    @CsvSource(delimiter = '|', value = {
            "frequencyType | null",
            "frequencyType | '\"MONTHLY\"'",
            "frequencyType | 0",
            "daysOfWeek    | null",
            "daysOfWeek    | []",
            "daysOfWeek    | '[\"MONDAY\"]'",
            "startDate     | null",
            "startDate     | '\"2026-13-01\"'",
            "startDate     | '\"21/12/2026\"'",
            "endDate       | '\"2026-12-20\"'",
    })
    void invalidScheduleFieldReturns400WithFieldName(String field, String jsonValue) throws Exception {
        expectFieldError(send(post(HABITS), body(Map.of("schedule", schedule(Map.of(field, jsonValue))))),
                "schedule." + field);
        verifyNoInteractions(habitService);
    }

    @Test
    void nullDayOfWeekIsRejected() throws Exception {
        send(post(HABITS), body(Map.of("schedule", schedule(Map.of("daysOfWeek", "[null]")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(habitService);
    }

    @Test
    void dailyScheduleMustContainAllSevenDays() throws Exception {
        expectFieldError(send(post(HABITS), body(Map.of("schedule",
                schedule(Map.of("frequencyType", "\"DAILY\""))))), "schedule.daysOfWeek");
        verifyNoInteractions(habitService);

        send(post(HABITS), body(Map.of("schedule", schedule(Map.of("frequencyType", "\"DAILY\"",
                "daysOfWeek", "[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"]")))))
                .andExpect(status().isCreated());
    }

    @Test
    void endDateMayEqualStartDateOrBeNull() throws Exception {
        send(post(HABITS), body(Map.of("schedule", schedule(Map.of("endDate", "\"2026-12-21\"")))))
                .andExpect(status().isCreated());
        send(post(HABITS), body(Map.of("schedule", schedule(Map.of("endDate", "null")))))
                .andExpect(status().isCreated());
    }

    @Test
    void lengthLimits() throws Exception {
        send(post(HABITS), body(Map.of("title", quoted("a".repeat(150)), "unit", quoted("a".repeat(30)))))
                .andExpect(status().isCreated());
        expectFieldError(send(post(HABITS), body(Map.of("title", quoted("a".repeat(151))))), "title");
        expectFieldError(send(post(HABITS), body(Map.of("unit", quoted("a".repeat(31))))), "unit");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"{}", "{\"status\": null}", "{\"status\": \"DELETED\"}"})
    void invalidStatusReturns400(String json) throws Exception {
        expectFieldError(send(patch(HABITS + "/1/status"), json), "status");
        verifyNoInteractions(habitService);
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        expectFieldError(send(put(HABITS + "/abc"), body(Map.of())), "habitId");
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mockMvc.perform(post(HABITS).contentType(MediaType.APPLICATION_JSON).content(body(Map.of())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        verifyNoInteractions(habitService);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + TestJwt.member())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static void expectFieldError(ResultActions result, String field) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[?(@.field == '" + field + "')]").exists());
    }

    /** Body hợp lệ, ghi đè vài trường bằng giá trị JSON cho sẵn. */
    private static String body(Map<String, String> overrides) {
        var values = new LinkedHashMap<String, String>();
        values.put("title", "\"Đọc sách\"");
        values.put("categoryId", "2");
        values.put("unit", "\"phút\"");
        values.put("targetValue", "30");
        values.put("schedule", schedule(Map.of()));
        return json(values, overrides);
    }

    private static String schedule(Map<String, String> overrides) {
        var values = new LinkedHashMap<String, String>();
        values.put("frequencyType", "\"CUSTOM\"");
        values.put("daysOfWeek", "[\"MON\",\"WED\"]");
        values.put("startDate", "\"2026-12-21\"");
        return json(values, overrides);
    }

    private static String json(Map<String, String> values, Map<String, String> overrides) {
        values.putAll(overrides);
        return values.entrySet().stream().map(e -> quoted(e.getKey()) + ":" + e.getValue())
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static String quoted(String value) {
        return '"' + value + '"';
    }
}
