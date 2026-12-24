package com.slop.orot.infra.ai_external;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.io.IOException;
import java.time.Duration;
import com.slop.orot.infra.ai.LlmException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StructuredChatClientTest {

    record Sample(String answer, Integer score) {
    }

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("답변 타입의 JSON schema를 OpenAI 구조화 출력(response_format=json_schema)으로 보낸다")
    void sendsJsonSchemaResponseFormat() throws IOException {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = """
                    {"id":"c1","object":"chat.completion","created":1,"model":"gpt-test-2024",
                     "choices":[{"index":0,"finish_reason":"stop",
                       "message":{"role":"assistant","content":"{\\"answer\\":\\"ok\\",\\"score\\":3}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder()
                        .baseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                        .apiKey("test-key")
                        .maxRetries(0)
                        .build())
                .build();
        StructuredChatClient client = new StructuredChatClient(ChatClient.builder(chatModel));

        StructuredChatResult<Sample> result = client.call("gpt-test", "system", "user", Sample.class);

        assertThat(result.entity()).isEqualTo(new Sample("ok", 3));
        assertThat(result.modelName()).isEqualTo("gpt-test-2024");
        assertThat(requestBody.get()).contains("\"response_format\"", "\"json_schema\"", "\"answer\"", "\"score\"");
    }

    @Test
    void 요청별_시간제한이_클라이언트_기본값보다_우선한다() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            try { Thread.sleep(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            byte[] body = """
                    {"id":"slow","object":"chat.completion","created":1,"model":"gpt-test",
                     "choices":[{"index":0,"finish_reason":"stop",
                       "message":{"role":"assistant","content":"{\\"answer\\":\\"late\\",\\"score\\":3}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            try {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var out = exchange.getResponseBody()) { out.write(body); }
            } catch (IOException expected) {
                // 클라이언트가 제한 시간에 연결을 닫은 경우다.
            }
        });
        server.start();
        var model = OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                .apiKey("test-key").timeout(Duration.ofSeconds(60)).maxRetries(0).build()).build();
        var client = new StructuredChatClient(ChatClient.builder(model));
        assertThatThrownBy(() -> client.call("gpt-test", "system", "synthetic data", Sample.class,
                Duration.ofMillis(200), 3000)).isInstanceOf(LlmException.class);
    }
}
