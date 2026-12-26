package com.slop.orot.infra.ai_external;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 챗봇이 검색할 글을 tbl_chatbot_document(pgvector)에 저장하고 찾는다.
 * 글을 저장하거나 찾을 때 OpenAI로 글을 숫자(임베딩)로 바꾼다. 읽기와 삭제만 할 때는 OpenAI를 부르지 않는다.
 */
@Component
public class ChatbotDocumentStore {

    // 글이 바뀌었는지 비교하는 값의 metadata 이름
    public static final String HASH_KEY = "hash";

    private static final String TABLE_NAME = "tbl_chatbot_document";

    // tbl_chatbot_document.embedding의 크기와 같아야 한다
    private static final int DIMENSIONS = 1536;

    private final JdbcTemplate jdbcTemplate;
    private final PgVectorStore vectorStore;

    public ChatbotDocumentStore(JdbcTemplate jdbcTemplate,
                                @Value("${spring.ai.openai.api-key:}") String apiKey,
                                @Value("${spring.ai.openai.base-url:https://api.openai.com/v1}") String baseUrl,
                                @Value("${chatbot.embedding.model}") String model,
                                @Value("${chatbot.embedding.timeout-seconds}") long timeoutSeconds) {
        this.jdbcTemplate = jdbcTemplate;
        // 다시 시도하지 않는다. 저장은 1분 뒤 다시 하고, 검색은 참여자가 기다리고 있다
        OpenAiEmbeddingModel embeddingModel = OpenAiEmbeddingModel.builder()
                // 비교용 값 같은 metadata가 글의 뜻에 섞이지 않게 본문만 보낸다
                .metadataMode(MetadataMode.NONE)
                .options(OpenAiEmbeddingOptions.builder()
                        .apiKey(apiKey)
                        .baseUrl(baseUrl)
                        .model(model)
                        .dimensions(DIMENSIONS)
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .maxRetries(0)
                        .build())
                .build();
        // 테이블은 infra/sql로 만든다. 글이 적어 인덱스 없이 전체를 비교한다
        this.vectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .vectorTableName(TABLE_NAME)
                .dimensions(DIMENSIONS)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.NONE)
                .initializeSchema(false)
                .build();
    }

    /**
     * 저장된 글의 번호와 비교용 값을 모두 읽는다.
     *
     * @return 글 번호별 비교용 값
     */
    public Map<UUID, String> findHashes() {
        Map<UUID, String> hashes = new HashMap<>();
        jdbcTemplate.query("SELECT id, metadata ->> '" + HASH_KEY + "' AS hash FROM " + TABLE_NAME,
                row -> {
                    hashes.put(row.getObject("id", UUID.class), row.getString("hash"));
                });
        return hashes;
    }

    /**
     * 글을 저장한다. 같은 번호의 글이 있으면 덮어쓴다.
     *
     * @param documents 저장할 글. 번호는 UUID 문자열이어야 한다
     */
    public void save(List<Document> documents) {
        vectorStore.add(documents);
    }

    /**
     * 글을 지운다.
     *
     * @param ids 지울 글 번호
     */
    public void delete(Collection<UUID> ids) {
        vectorStore.delete(ids.stream().map(UUID::toString).toList());
    }

    /**
     * 질문과 뜻이 가까운 글을 가까운 순서로 찾는다.
     *
     * @param query 질문
     * @param limit 찾을 최대 개수
     * @return 찾은 글
     */
    public List<Document> search(String query, int limit) {
        return vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(limit).build());
    }

    public List<Document> searchProblems(String query, int limit) {
        return vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(limit)
                .filterExpression("type == 'PROBLEM'").build());
    }
}
