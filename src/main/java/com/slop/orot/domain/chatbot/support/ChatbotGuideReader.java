package com.slop.orot.domain.chatbot.support;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 저장소에 있는 이용 안내와 분야 소개 글을 읽는다. 파일은 서버가 켜질 때 한 번만 읽는다.
 */
@Component
public class ChatbotGuideReader {

    private static final String HEADING = "## ";

    private final List<ChatbotDocument> documents;

    public ChatbotGuideReader() {
        List<ChatbotDocument> read = new ArrayList<>();
        read.addAll(parse(ChatbotDocumentType.GUIDE, readFile("chatbot/guide.md")));
        read.addAll(parse(ChatbotDocumentType.FIELD, readFile("chatbot/field.md")));
        this.documents = List.copyOf(read);
    }

    public List<ChatbotDocument> readAll() {
        return documents;
    }

    // "## 제목"마다 글 하나로 나눈다. 첫 제목 앞의 설명은 버린다
    static List<ChatbotDocument> parse(ChatbotDocumentType type, String markdown) {
        List<ChatbotDocument> parsed = new ArrayList<>();
        String title = null;
        StringBuilder body = new StringBuilder();
        for (String line : markdown.lines().toList()) {
            if (line.startsWith(HEADING)) {
                add(parsed, type, title, body);
                title = line.substring(HEADING.length()).trim();
                body.setLength(0);
            } else {
                body.append(line).append('\n');
            }
        }
        add(parsed, type, title, body);
        return parsed;
    }

    private static void add(List<ChatbotDocument> parsed, ChatbotDocumentType type, String title, StringBuilder body) {
        if (title != null) {
            parsed.add(new ChatbotDocument(type, title, null, title + "\n" + body.toString().trim()));
        }
    }

    private static String readFile(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("챗봇 안내 글을 읽지 못했습니다. path=" + path, e);
        }
    }
}
