package com.slop.orot.infra.ai_external;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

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
}
