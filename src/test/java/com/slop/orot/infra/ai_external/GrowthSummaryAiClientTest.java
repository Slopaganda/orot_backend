package com.slop.orot.infra.ai_external;

import com.slop.orot.infra.ai.LlmException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GrowthSummaryAiClientTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) { server.stop(0); }
    }

    @Test
    void OpenAI_인증과_모델과_출력_제한을_전달한다() throws IOException {
        var authorization = new AtomicReference<String>();
        var requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = """
                    {"id":"growth-1","object":"chat.completion","created":1,"model":"gpt-4o-mini",
                     "choices":[{"index":0,"finish_reason":"stop",
                       "message":{"role":"assistant","content":"{\\"summary\\":\\"검증 요약\\"}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        var client = localClient();
        assertThat(client.generate("system", "synthetic evaluation data")).isEqualTo("검증 요약");
        assertThat(authorization.get()).isEqualTo("Bearer test-key");
        var request = new JsonMapper().readTree(requestBody.get());
        assertThat(request.get("model").asString()).isEqualTo("gpt-4o-mini");
        assertThat(request.get("max_completion_tokens").asInt()).isEqualTo(3000);
        assertThat(request.get("response_format").get("type").asString()).isEqualTo("json_schema");

        // 채팅 전용 설정이 있으면 공통 연결 정보보다 우선해야 한다.
        new ApplicationContextRunner().withUserConfiguration(GrowthSummaryAiClient.class)
                .withPropertyValues("spring.ai.openai.api-key=common-key",
                        "spring.ai.openai.base-url=http://127.0.0.1:1/v1",
                        "spring.ai.openai.chat.api-key=chat-key",
                        "spring.ai.openai.chat.base-url=http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(GrowthSummaryAiClient.class).generate("system", "synthetic data"))
                            .isEqualTo("검증 요약");
                });
        assertThat(authorization.get()).isEqualTo("Bearer chat-key");
    }

    @Test
    void 서버_오류는_자동으로_재시도하지_않는다() throws IOException {
        var attempts = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            attempts.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            byte[] body = "{\"error\":{\"message\":\"unavailable\",\"type\":\"server_error\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(503, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        var client = localClient();
        assertThatThrownBy(() -> client.generate("system", "synthetic evaluation data")).isInstanceOf(LlmException.class);
        assertThat(attempts.get()).isEqualTo(1);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "STATISTICS_OPENAI_LIVE_TEST", matches = "true")
    void 실제_OpenAI에서_성장_요약_응답을_받는다() {
        String apiKey = System.getenv("STATISTICS_OPENAI_API_KEY");
        assertThat(apiKey).isNotBlank();
        var client = new GrowthSummaryAiClient(apiKey, "https://api.openai.com/v1", "gpt-4o-mini", 45);
        String summary = client.generate("한국어로 학습 성장 요약을 한 문장으로 작성한다.",
                "가상 테스트 데이터: 연습 문제 3회 완료, 백엔드 숙련도 3점. 실제 사용자 정보는 없다.");
        assertThat(summary).isNotBlank().hasSizeLessThanOrEqualTo(6000);
    }

    private GrowthSummaryAiClient localClient() {
        return new GrowthSummaryAiClient("test-key", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "gpt-4o-mini", 45);
    }
}
