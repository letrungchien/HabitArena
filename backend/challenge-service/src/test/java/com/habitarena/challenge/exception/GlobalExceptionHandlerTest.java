package com.habitarena.challenge.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import com.habitarena.challenge.config.CorrelationIdFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void businessExceptionUsesItsStatusAndCode() throws Exception {
        mockMvc.perform(get("/dummy/conflict").header("X-Correlation-Id", "abc-12345"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("ALREADY_JOINED_CHALLENGE"))
                .andExpect(jsonPath("$.error.message").value("Bạn đã tham gia thử thách này."))
                .andExpect(jsonPath("$.meta.correlationId").value("abc-12345"))
                .andExpect(jsonPath("$.meta.timestampUtc").exists());
    }

    @Test
    void generatesCorrelationIdWhenMissing() throws Exception {
        mockMvc.perform(get("/dummy/not-found"))
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.meta.correlationId").isNotEmpty());
    }

    @Test
    void notFoundReturns404() throws Exception {
        mockMvc.perform(get("/dummy/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy thử thách."));
    }

    @Test
    void validationErrorListsInvalidFields() throws Exception {
        mockMvc.perform(post("/dummy/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("name"));
    }

    @Test
    void unexpectedErrorReturns500WithoutLeakingDetails() throws Exception {
        mockMvc.perform(get("/dummy/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Đã có lỗi xảy ra, vui lòng thử lại sau."));
    }

    record DummyRequest(@NotBlank String name) {
    }

    @RestController
    static class DummyController {

        @GetMapping("/dummy/conflict")
        void conflict() {
            throw new BusinessException(ErrorCode.ALREADY_JOINED_CHALLENGE);
        }

        @GetMapping("/dummy/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Không tìm thấy thử thách.");
        }

        @PostMapping("/dummy/validate")
        void validate(@Valid @RequestBody DummyRequest request) {
        }

        @GetMapping("/dummy/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
