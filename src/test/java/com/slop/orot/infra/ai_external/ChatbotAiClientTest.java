package com.slop.orot.infra.ai_external;

import com.slop.orot.infra.ai.LlmException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatbotAiClientTest {

    private final List<JsonNode> requests = new ArrayList<>();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    @DisplayName("지시문, 지난 대화, 질문을 순서대로 보내고 답변을 읽는다")
    void answer() throws IOException {
        ChatbotAiClient client = client(200, """
                {"id":"chat-1","object":"chat.completion","created":1,"model":"gpt-6-luna",
                 "choices":[{"index":0,"finish_reason":"stop",
                   "message":{"role":"assistant","content":"{\\"answer\\":\\"고칠 수 없어요.\\",\\"sourceNumbers\\":[1]}"}}]}
                """);

        ChatbotAiClient.Result result = client.answer("규칙 {code}",
                List.of(new UserMessage("앞 질문 {a}"), new AssistantMessage("앞 답변")), "if (x) { return; }");

        assertThat(result).isEqualTo(new ChatbotAiClient.Result("고칠 수 없어요.", List.of(1)));
        JsonNode request = requests.getFirst();
        assertThat(request.get("model").asString()).isEqualTo("gpt-6-luna");
        assertThat(request.get("reasoning_effort").asString()).isEqualTo("low");
        // 추론을 켠 GPT-6 모델은 temperature를 받으면 오류를 낸다
        assertThat(request.has("temperature")).isFalse();
        assertThat(request.get("response_format").get("type").asString()).isEqualTo("json_schema");
        assertThat(request.get("messages").values()).extracting(message -> message.get("role").asString())
                .containsExactly("system", "user", "assistant", "user");
        // 중괄호가 든 글이 치환되거나 오류를 내지 않고 그대로 간다
        assertThat(request.get("messages").toString())
                .contains("규칙 {code}", "앞 질문 {a}", "if (x) { return; }");
    }

    @Test
    @DisplayName("오류가 나면 다시 시도하지 않고 LlmException을 던진다")
    void noRetry() throws IOException {
        ChatbotAiClient client = client(503, "{\"error\":{\"message\":\"unavailable\",\"type\":\"server_error\"}}");

        assertThatThrownBy(() -> client.answer("규칙", List.of(), "질문")).isInstanceOf(LlmException.class);
        assertThat(requests).hasSize(1);
    }

    @Test
    void readsGeneratedTitleFromStructuredAnswer() throws IOException {
        ChatbotAiClient client = client(200, """
                {"id":"chat-2","object":"chat.completion","created":1,"model":"gpt-6-luna",
                 "choices":[{"index":0,"finish_reason":"stop",
                   "message":{"role":"assistant","content":"{\\"answer\\":\\"답변\\",\\"sourceNumbers\\":[],\\"title\\":\\"제출과 평가 안내\\"}"}}]}
                """);
        assertThat(client.answer("대화 제목 생성", List.of(), "질문").title()).isEqualTo("제출과 평가 안내");
        assertThat(requests.getFirst().get("response_format").get("json_schema").get("schema")
                .get("properties").has("title")).isTrue();
    }

    private ChatbotAiClient client(int status, String responseBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(new JsonMapper().readTree(exchange.getRequestBody().readAllBytes()));
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return new ChatbotAiClient("test-key", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "gpt-6-luna", "low", 5);
    }

    @Test
    void readsPurposeRouteUsingSeparateStructuredSchema() throws IOException {
        ChatbotAiClient client = client(200, """
                {"id":"route-1","object":"chat.completion","created":1,"model":"gpt-6-luna",
                 "choices":[{"index":0,"finish_reason":"stop",
                   "message":{"role":"assistant","content":"{\\"purpose\\":\\"GUIDE\\",\\"decision\\":\\"ANSWER\\"}"}}]}
                """);
        var route = client.route("의도 판정", List.of(), "포인트는 어떻게 받아요?");
        assertThat(route.purpose()).isEqualTo(com.slop.orot.domain.chatbot.entity.ChatPurpose.GUIDE);
        assertThat(route.decision()).isEqualTo(ChatbotAiClient.Decision.ANSWER);
        assertThat(requests.getFirst().get("max_completion_tokens").asInt()).isEqualTo(1000);
    }
}
