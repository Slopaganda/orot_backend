package com.slop.orot.domain.chatbot.support;

// 메시지를 다시 열 때도 같은 출처와 문제 카드를 표시하기 위한 스냅샷이다.
public record ChatSource(ChatbotDocumentType type, String title, Long problemId) {
    public static ChatSource from(ChatbotDocument document) {
        return new ChatSource(document.type(), document.title(), document.problemId());
    }
}
