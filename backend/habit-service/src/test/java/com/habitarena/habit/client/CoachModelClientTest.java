package com.habitarena.habit.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.config.AiProperties;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.support.FakeAiProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T063, T066: gọi AI qua Spring AI thật tới nhà cung cấp giả, gồm timeout, lỗi HTTP và câu trả lời hỏng. */
@ExtendWith(OutputCaptureExtension.class)
class CoachModelClientTest {

    private static final String API_KEY = "test-key-1234567890";
    private static final Duration TIMEOUT = Duration.ofSeconds(1);
    private static final CoachStats STATS =
            new CoachStats("phút", 30, 7, 6, 4, 27.5, 24.0, 2, 15, 45);
    private static final String VALID = """
            {"summaryText": "Tốt lắm", "suggestedTarget": 25, "suggestedDaysPerWeek": 6, "rationale": "Vừa sức"}""";

    private FakeAiProvider provider;

    @BeforeEach
    void setUp() {
        provider = new FakeAiProvider();
    }

    @AfterEach
    void tearDown() {
        provider.close();
    }

    @Test
    void sendsOnlyAggregatedStatsWithConfiguredLimits() throws Exception {
        provider.replyContent(VALID);
        assertThat(client(0.2).suggest(STATS)).isEqualTo(new CoachSuggestion("Tốt lắm", 25, 6, "Vừa sức"));

        FakeAiProvider.Received request = provider.requests().getFirst();
        assertThat(request.path()).isEqualTo("/v1/chat/completions");
        assertThat(request.authorization()).isEqualTo("Bearer " + API_KEY);
        assertThat(request.body().get("model").asText()).isEqualTo("fake-model");
        assertThat(request.body().get("temperature").asDouble()).isEqualTo(0.2);
        assertThat(request.body().get("max_completion_tokens").asInt()).isEqualTo(2000);
        assertThat(request.body().at("/response_format/type").asText()).isEqualTo("json_object");
        // Danh sách trường đóng: thêm trường mới vào CoachStats thì phải xem lại quyền riêng tư ở đây
        JsonNode sent = new ObjectMapper().readTree(request.userMessage().substring(request.userMessage().indexOf('{')));
        List<String> fields = new ArrayList<>();
        sent.fieldNames().forEachRemaining(fields::add);
        assertThat(fields).containsExactlyInAnyOrder("unit", "currentTarget", "currentDaysPerWeek", "dueDays",
                "completedDays", "averageAchievedValue", "averageSessionMinutes", "currentStreak", "minTarget",
                "maxTarget");
    }

    @Test
    void omitsTemperatureWhenNotConfigured() {
        provider.replyContent(VALID);
        client(null).suggest(STATS);
        assertThat(provider.requests().getFirst().body().has("temperature")).isFalse();
    }

    @Test
    void acceptsJsonInsideMarkdownFenceAndIgnoresExtraFields() {
        provider.replyContent("```json\n" + VALID.replace("{", "{\"note\": \"x\", ") + "\n```");
        assertThat(client(0.2).suggest(STATS).suggestedTarget()).isEqualTo(25);
    }

    @Test
    void repeatedFieldUsesLastValue() {
        provider.replyContent(VALID.replace("}", ", \"suggestedTarget\": 20}"));
        assertThat(client(0.2).suggest(STATS)).isEqualTo(new CoachSuggestion("Tốt lắm", 20, 6, "Vừa sức"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "null", "Xin lỗi, tôi không giúp được.", "[]", "{\"summaryText\": \"bị cắt giữa ch",
            "{\"suggestedTarget\": 25.5}", "{\"suggestedTarget\": \"25\"}", "{\"suggestedTarget\": \"hai lăm\"}",
            "{\"suggestedTarget\": 99999999999}", "{\"suggestedDaysPerWeek\": [1, 2]}"})
    void unusableContentIsInvalidResponse(String content) {
        provider.replyContent(content);
        assertFailsWith(ErrorCode.AI_RESPONSE_INVALID);
    }

    @ParameterizedTest
    @CsvSource({"400", "401", "403", "404", "429", "500", "503"})
    void providerErrorIsUnavailableWithoutRetry(int status) {
        provider.replyRaw(status, "{\"error\": {\"message\": \"failed\"}}");
        assertFailsWith(ErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(provider.requests()).hasSize(1);
    }

    @Test
    void brokenHttpResponsesAreUnavailable() {
        provider.replyRaw(200, "<html>Bad gateway</html>");
        assertFailsWith(ErrorCode.AI_PROVIDER_UNAVAILABLE);
        provider.dropConnection();
        assertFailsWith(ErrorCode.AI_PROVIDER_UNAVAILABLE);
    }

    @Test
    void responseWithoutChoicesIsInvalid() {
        provider.replyRaw(200, "{\"id\": \"x\", \"object\": \"chat.completion\", \"model\": \"m\", \"choices\": []}");
        assertFailsWith(ErrorCode.AI_RESPONSE_INVALID);
    }

    @Test
    void unreachableProviderIsUnavailable() {
        provider.close();
        assertFailsWith(ErrorCode.AI_PROVIDER_UNAVAILABLE);
    }

    @Test
    void slowProviderIsCutOffAtTimeout() {
        CoachModelClient client = client(0.2);
        provider.replyAfter(5000, VALID);
        assertCutOff(client);
        provider.dripBody(5000);
        assertCutOff(client);
    }

    @Test
    void apiKeyEchoedByProviderIsNotLogged(CapturedOutput output) {
        provider.replyRaw(401, "{\"error\": {\"message\": \"Incorrect API key: " + API_KEY + "\"}}");
        assertFailsWith(ErrorCode.AI_PROVIDER_UNAVAILABLE);
        assertThat(output).contains("Incorrect API key").doesNotContain(API_KEY);
    }

    @ParameterizedTest
    @CsvSource({"'', m", "replace_with_ai_provider_api_key, m", "k, ''", "k, placeholder-model-name"})
    void unconfiguredClientNeverCallsOut(String apiKey, String model) {
        CoachModelClient client = new CoachModelClient(
                new AiProperties(provider.baseUrl(), apiKey, model, TIMEOUT, 0.2, 2000, 5), new ObjectMapper());
        assertThatThrownBy(() -> client.suggest(STATS)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.AI_PROVIDER_UNAVAILABLE));
        assertThat(provider.requests()).isEmpty();
    }

    private CoachModelClient client(Double temperature) {
        return new CoachModelClient(new AiProperties(provider.baseUrl(), API_KEY, "fake-model", TIMEOUT, temperature,
                2000, 5), new ObjectMapper());
    }

    private void assertFailsWith(ErrorCode expected) {
        assertThatThrownBy(() -> client(0.2).suggest(STATS)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
    }

    private void assertCutOff(CoachModelClient client) {
        long start = System.nanoTime();
        assertThatThrownBy(() -> client.suggest(STATS)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.AI_PROVIDER_UNAVAILABLE));
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(TIMEOUT.plusMillis(1500));
    }
}
