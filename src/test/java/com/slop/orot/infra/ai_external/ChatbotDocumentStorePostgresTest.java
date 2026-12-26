package com.slop.orot.infra.ai_external;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.document.Document;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 pgvector로 저장, 검색, 삭제를 확인한다. OpenAI는 가짜 서버로 대신한다.
 * 검증 전용 DB 주소를 환경변수로 줄 때만 돈다. (예: jdbc:postgresql://localhost:5432/orot_chatbot_it)
 */
@EnabledIfEnvironmentVariable(named = "CHATBOT_IT_JDBC_URL", matches = "jdbc:postgresql://.+")
class ChatbotDocumentStorePostgresTest {

    private final List<String> requestedModels = new ArrayList<>();
    private final List<String> requestedInputs = new ArrayList<>();
    private HttpServer openAi;
    private JdbcTemplate jdbcTemplate;
    private ChatbotDocumentStore store;

    @BeforeEach
    void setUp() throws IOException {
        String url = System.getenv("CHATBOT_IT_JDBC_URL");
        URI uri = URI.create(url.substring("jdbc:".length()));
        // 테이블을 비우므로 검증 전용 DB인지 먼저 확인한다
        assertThat(uri.getHost()).isIn("127.0.0.1", "localhost");
        assertThat(uri.getPath()).isEqualTo("/orot_chatbot_it");
        // 주소 뒤의 매개변수(PGDBNAME 등)로 다른 DB에 연결되는 것을 막는다
        assertThat(uri.getQuery()).isNull();
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url,
                System.getenv("CHATBOT_IT_DB_USER"), System.getenv("CHATBOT_IT_DB_PASSWORD"));
        new ResourceDatabasePopulator(new FileSystemResource("infra/sql/16_chatbot_document_schema.sql"))
                .execute(dataSource);
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("TRUNCATE tbl_chatbot_document");

        openAi = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        openAi.createContext("/v1/embeddings", exchange -> {
            JsonNode request = new JsonMapper().readTree(exchange.getRequestBody().readAllBytes());
            requestedModels.add(request.get("model").asString());
            requestedInputs.add(request.get("input").toString());
            byte[] body = embeddingResponse(request.get("input")).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        openAi.start();
        store = new ChatbotDocumentStore(jdbcTemplate, "test-key",
                "http://127.0.0.1:" + openAi.getAddress().getPort() + "/v1", "text-embedding-3-small", 5);
    }

    @AfterEach
    void tearDown() {
        if (openAi != null) {
            openAi.stop(0);
        }
    }

    @Test
    @DisplayName("저장한 글을 가까운 순서로 찾고, 같은 번호는 덮어쓰고, 지운 글은 나오지 않는다")
    void saveSearchDelete() {
        UUID pointId = UUID.randomUUID();
        UUID submitId = UUID.randomUUID();
        store.save(List.of(
                document(pointId, "포인트 안내", "처음"),
                document(submitId, "제출 안내", "처음")));

        assertThat(store.search("제출", 2)).extracting(Document::getId)
                .containsExactly(submitId.toString(), pointId.toString());
        assertThat(store.search("포인트", 1)).extracting(Document::getText).containsExactly("포인트 안내");
        assertThat(requestedModels).containsOnly("text-embedding-3-small");
        assertThat(requestedInputs).first().asString().contains("포인트 안내").doesNotContain("hash", "처음");

        store.save(List.of(document(pointId, "포인트 새 안내", "바뀜")));
        assertThat(store.findHashes()).containsExactlyInAnyOrderEntriesOf(Map.of(pointId, "바뀜", submitId, "처음"));

        store.delete(List.of(submitId));
        assertThat(store.search("제출", 5)).extracting(Document::getText).containsExactly("포인트 새 안내");
    }

    private static Document document(UUID id, String content, String hash) {
        return new Document(id.toString(), content, Map.of(ChatbotDocumentStore.HASH_KEY, hash, "problemId", 7L));
    }

    // "제출"이 들어 있으면 첫째 축, "포인트"가 들어 있으면 둘째 축을 가리키는 값을 만든다
    private static String embeddingResponse(JsonNode input) {
        List<String> data = new ArrayList<>();
        List<JsonNode> texts = new ArrayList<>();
        if (input.isArray()) {
            input.forEach(texts::add);
        } else {
            texts.add(input);
        }
        for (JsonNode text : texts) {
            float[] vector = new float[1536];
            vector[0] = text.asString().contains("제출") ? 1 : 0.1f;
            vector[1] = text.asString().contains("포인트") ? 1 : 0.1f;
            data.add("{\"object\":\"embedding\",\"index\":%d,\"embedding\":%s}"
                    .formatted(data.size(), new JsonMapper().writeValueAsString(vector)));
        }
        return "{\"object\":\"list\",\"model\":\"text-embedding-3-small\",\"data\":[%s],\"usage\":{\"prompt_tokens\":1,\"total_tokens\":1}}"
                .formatted(String.join(",", data));
    }
}
