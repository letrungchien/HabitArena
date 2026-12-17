package com.habitarena.challenge.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import com.habitarena.challenge.config.CorrelationIdFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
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

    // ---------------------------------------------------------------- T020: lỗi quyền và dữ liệu đầu vào

    @Test
    void notResourceOwnerReturns403() throws Exception {
        mockMvc.perform(get("/dummy/not-owner"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NOT_RESOURCE_OWNER"))
                .andExpect(jsonPath("$.error.message").value("Bạn không có quyền thao tác trên tài nguyên này."));
    }

    @Test
    void accessDeniedFromPreAuthorizeReturns403Not500() throws Exception {
        mockMvc.perform(get("/dummy/denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void nonNumericPathIdReturns400() throws Exception {
        mockMvc.perform(get("/dummy/items/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("id"));
    }

    @Test
    void outOfRangeQueryParamReturns400() throws Exception {
        mockMvc.perform(get("/dummy/page").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("size"));
    }

    @Test
    void missingRequiredQueryParamReturns400() throws Exception {
        mockMvc.perform(get("/dummy/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("q"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/dummy/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void nonJsonBodyReturns415Not500() throws Exception {
        mockMvc.perform(post("/dummy/validate").contentType(MediaType.TEXT_PLAIN).content("name=a"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void wrongHttpMethodReturns405Not500() throws Exception {
        mockMvc.perform(get("/dummy/validate"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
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

        @GetMapping("/dummy/not-owner")
        void notOwner() {
            throw new BusinessException(ErrorCode.NOT_RESOURCE_OWNER);
        }

        @GetMapping("/dummy/denied")
        void denied() {
            throw new AccessDeniedException("Access Denied");
        }

        @GetMapping("/dummy/items/{id}")
        void item(@PathVariable Long id) {
        }

        @GetMapping("/dummy/page")
        void page(@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        }

        @GetMapping("/dummy/search")
        void search(@RequestParam String q) {
        }

        @GetMapping("/dummy/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
