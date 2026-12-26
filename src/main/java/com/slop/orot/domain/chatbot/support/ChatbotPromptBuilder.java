package com.slop.orot.domain.chatbot.support;

import org.springframework.stereotype.Component;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import java.util.List;
import java.util.Map;

/**
 * 챗봇의 규칙과 찾은 글을 담은 지시문을 만든다.
 */
@Component
public class ChatbotPromptBuilder {

    // 화면에 보이는 챗봇 이름. 프론트의 이름과 같아야 한다
    private static final String BOT_NAME = "연못지기";

    private static final String COMMON = readPrompt("common").replace("{{botName}}", BOT_NAME);
    private static final String ROUTE = readPrompt("route");
    private static final Map<ChatPurpose, String> PURPOSES = Map.of(
            ChatPurpose.GUIDE, readPrompt("guide"),
            ChatPurpose.PROBLEM, readPrompt("problem"),
            ChatPurpose.FIELD, readPrompt("field"),
            ChatPurpose.COMFORT, readPrompt("comfort"),
            ChatPurpose.AUTO, "현재 목적은 미정이다. 이용 안내, 문제 찾기, 분야 상담, 지친 마음 위로 중 원하는 도움을 확인한다.");

    public String routingPrompt(ChatPurpose purpose) {
        return ROUTE.replace("{{purpose}}", purpose.name());
    }

    private static String readPrompt(String name) {
        try {
            return new ClassPathResource("chatbot/prompts/" + name + ".md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new UncheckedIOException("챗봇 프롬프트를 읽지 못했습니다: " + name, error);
        }
    }

    /**
     * 지시문을 만든다.
     *
     * @param documents 질문과 가까운 글. AI가 고르는 번호는 이 순서대로 1부터 시작한다
     * @return 지시문
     */
    public String systemPrompt(List<ChatbotDocument> documents) {
        return systemPrompt(documents, ChatPurpose.AUTO);
    }

    public String systemPrompt(List<ChatbotDocument> documents, ChatPurpose purpose) {
        StringBuilder numbered = new StringBuilder();
        for (int i = 0; i < documents.size(); i++) {
            ChatbotDocument document = documents.get(i);
            numbered.append("<document number=\"").append(i + 1)
                    .append("\" type=\"").append(document.type()).append("\">\n")
                    .append(escape(document.content()))
                    .append("\n</document>\n");
        }
        return COMMON + "\n\n" + PURPOSES.get(purpose) + "\n\n<documents>\n"
                + (documents.isEmpty() ? "(찾은 글 없음)" : numbered.toString().strip()) + "\n</documents>";
    }

    // 기업이 쓴 문제 글이 태그를 닫고 지시문인 척하지 못하게 한다
    private static String escape(String content) {
        return content.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
