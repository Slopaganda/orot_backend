package com.slop.orot.domain.chatbot.dto;

import com.slop.orot.domain.chatbot.entity.ChatSession;

import java.time.LocalDateTime;

// 지난 대화 목록의 한 줄. title은 첫 질문의 앞부분이고, 분야 상담으로 시작했으면 "분야 상담: 백엔드"처럼 추천 분야다
public record ChatSessionResponse(Long sessionId, String title, LocalDateTime createdAt) {

    public static ChatSessionResponse from(ChatSession session) {
        return new ChatSessionResponse(session.getChatSessionId(), session.getTitle(), session.getCreatedAt());
    }
}
