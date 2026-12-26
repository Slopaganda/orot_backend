package com.slop.orot.domain.chatbot.support;

import com.slop.orot.infra.ai_external.ChatbotDocumentStore;
import org.springframework.ai.document.Document;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 챗봇이 검색하는 글 하나.
 *
 * @param type      글 종류
 * @param title     출처로 보여 줄 제목
 * @param problemId 실무 문제 ID. PROBLEM이 아니면 null
 * @param content   검색하고 답변의 근거로 쓸 글
 */
public record ChatbotDocument(ChatbotDocumentType type, String title, Long problemId, String content) {

    private static final String TYPE_KEY = "type";
    private static final String TITLE_KEY = "title";
    private static final String PROBLEM_ID_KEY = "problemId";

    // 같은 원본이면 늘 같은 번호가 나와서, 다시 저장해도 행이 늘지 않는다
    public UUID id() {
        String key = type + ":" + (problemId == null ? title : problemId);
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    // 제목이나 내용이 바뀌면 값이 달라진다
    public String hash() {
        return DigestUtils.md5DigestAsHex((title + "\n" + content).getBytes(StandardCharsets.UTF_8));
    }

    public Document toStored() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(TYPE_KEY, type.name());
        metadata.put(TITLE_KEY, title);
        metadata.put(ChatbotDocumentStore.HASH_KEY, hash());
        if (problemId != null) {
            metadata.put(PROBLEM_ID_KEY, problemId);
        }
        return new Document(id().toString(), content, metadata);
    }

    public static ChatbotDocument fromStored(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        // JSON에서 읽은 숫자는 크기에 따라 Integer로 온다
        Number problemId = (Number) metadata.get(PROBLEM_ID_KEY);
        return new ChatbotDocument(
                ChatbotDocumentType.valueOf((String) metadata.get(TYPE_KEY)),
                (String) metadata.get(TITLE_KEY),
                problemId == null ? null : problemId.longValue(),
                document.getText());
    }
}
