package com.slop.orot.domain.chatbot.dto;

import com.slop.orot.domain.chatbot.entity.ChatSession;

import java.time.LocalDateTime;

// 지난 대화 목록의 한 줄. title은 첫 질문의 앞부분이다
public record ChatSessionResponse(Long sessionId, String title, LocalDateTime createdAt) {

    public static ChatSessionResponse from(ChatSession session) {
        return new ChatSessionResponse(session.getChatSessionId(), session.getTitle(), session.getCreatedAt());
    }
}
