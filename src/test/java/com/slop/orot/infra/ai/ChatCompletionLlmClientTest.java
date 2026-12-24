package com.slop.orot.infra.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 실제 LLM 대신 이 테스트가 띄운 작은 HTTP 서버에 요청을 보낸다.
class ChatCompletionLlmClientTest {

    private static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of("summary", Map.of("type", "string")),
            "required", List.of("summary"),
            "additionalProperties", false);

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private HttpServer server;
    private volatile String receivedBody;
    private volatile int responseStatus = 200;
    private volatile String responseBody = "{}";
    private volatile long responseDelayMillis = 0;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            sleep(responseDelayMillis);

            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(bytes);
            }
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    @DisplayName("지시문과 입력, 답변의 모양을 채팅 형식으로 보내고 최종 답변 글을 돌려준다")
    @SuppressWarnings("unchecked")
    void complete_sendsChatRequestAndReturnsContent() {
        responseBody = """
                {"id":"x","choices":[{"index":0,"message":{"role":"assistant","content":"{\\"summary\\":\\"잘했어요\\"}",
                "reasoning_content":"thinking...","tool_calls":[]},"finish_reason":"stop"}],"usage":{"total_tokens":10}}
                """;

        String content = clientWithTimeout(5).complete("채점 지시문", "한글 답안", SCHEMA);

        assertThat(content).isEqualTo("{\"summary\":\"잘했어요\"}");

        Map<String, Object> request = jsonMapper.readValue(receivedBody, Map.class);
        assertThat(request.get("model")).isEqualTo("test-model");
        assertThat(request.get("temperature")).isEqualTo(0.2);
        assertThat(request.get("max_tokens")).isEqualTo(3000);
        assertThat(request.get("stream")).isEqualTo(false);
        assertThat((List<Map<String, Object>>) request.get("messages")).containsExactly(
                Map.of("role", "system", "content", "채점 지시문"),
                Map.of("role", "user", "content", "한글 답안"));
        assertThat(request.get("response_format")).isEqualTo(Map.of(
                "type", "json_schema",
                "json_schema", Map.of("name", "response", "strict", true, "schema", SCHEMA)));
    }

    @Test
    @DisplayName("무작위 정도를 따로 정하면 설정값 대신 그 값을 보낸다")
    void complete_withTemperature_sendsGivenTemperature() {
        responseBody = """
                {"choices":[{"message":{"role":"assistant","content":"{}"},"finish_reason":"stop"}]}
                """;

        clientWithTimeout(5).complete("지시문", "입력", SCHEMA, 0.0);

        assertThat(jsonMapper.readValue(receivedBody, Map.class).get("temperature")).isEqualTo(0.0);
    }

    @Test
    @DisplayName("최종 답변이 비어 있고 생각 칸에 답이 있으면 그 글을 돌려준다")
    void complete_emptyContentWithReasoning_returnsReasoning() {
        responseBody = """
                {"choices":[{"message":{"role":"assistant","content":"","reasoning_content":"{\\"summary\\":\\"잘했어요\\"}"},
                "finish_reason":"stop"}]}
                """;

        String content = clientWithTimeout(5).complete("지시문", "입력", SCHEMA);

        assertThat(content).isEqualTo("{\"summary\":\"잘했어요\"}");
    }

    @Test
    @DisplayName("최종 답변과 생각 칸이 모두 비어 있으면 실패다")
    void complete_emptyContent_throws() {
        responseBody = """
                {"choices":[{"message":{"role":"assistant","content":"","reasoning_content":"  "},"finish_reason":"stop"}]}
                """;

        assertThatThrownBy(() -> clientWithTimeout(5).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("답변이 최대 길이에서 잘렸으면 실패다")
    void complete_truncated_throws() {
        responseBody = """
                {"choices":[{"message":{"role":"assistant","content":"{\\"items\\":["},"finish_reason":"length"}],
                 "usage":{"prompt_tokens":5518,"completion_tokens":2674}}
                """;

        assertThatThrownBy(() -> clientWithTimeout(5).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("promptTokens=5518");
    }

    @Test
    @DisplayName("답변 후보가 없으면 실패다")
    void complete_noChoices_throws() {
        responseBody = "{\"choices\":[]}";

        assertThatThrownBy(() -> clientWithTimeout(5).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("LLM 서버가 오류를 돌려주면 실패다 (시간 초과는 아니다)")
    void complete_serverError_throws() {
        responseStatus = 500;
        responseBody = "{\"error\":\"model crashed\"}";

        assertThatThrownBy(() -> clientWithTimeout(5).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("status=500")
                .hasMessageContaining("model crashed")
                .isNotInstanceOf(LlmTimeoutException.class);
    }

    @Test
    @DisplayName("LLM 서버가 JSON이 아닌 글을 돌려주면 실패다")
    void complete_notJson_throws() {
        responseBody = "<html>Bad Gateway</html>";

        assertThatThrownBy(() -> clientWithTimeout(5).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmException.class);
    }

    @Test
    @DisplayName("정해진 시간 안에 답이 오지 않으면 시간 초과로 실패다")
    void complete_timeout_throws() {
        responseDelayMillis = 3000;
        responseBody = "{\"choices\":[{\"message\":{\"content\":\"늦은 답\"},\"finish_reason\":\"stop\"}]}";

        assertThatThrownBy(() -> clientWithTimeout(1).complete("지시문", "입력", SCHEMA))
                .isInstanceOf(LlmTimeoutException.class);
    }

    private ChatCompletionLlmClient clientWithTimeout(long timeoutSeconds) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";

        return new ChatCompletionLlmClient(baseUrl, "test-model", 0.2, 3000, timeoutSeconds, jsonMapper);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
