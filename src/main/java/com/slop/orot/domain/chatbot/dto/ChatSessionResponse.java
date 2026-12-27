package com.slop.orot.domain.chatbot.dto;

import com.slop.orot.domain.chatbot.entity.ChatSession;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;

import java.time.LocalDateTime;

// 지난 대화 목록의 한 줄. title은 임시 제목, 문답 3쌍 후 생성한 제목 또는 직접 수정한 제목이다.
public record ChatSessionResponse(Long sessionId, String title, LocalDateTime createdAt, ChatPurpose purpose) {

    public ChatSessionResponse(Long sessionId, String title, LocalDateTime createdAt) {
        this(sessionId, title, createdAt, ChatPurpose.AUTO);
    }

    public static ChatSessionResponse from(ChatSession session) {
        return new ChatSessionResponse(session.getChatSessionId(), session.getTitle(), session.getCreatedAt(), session.getPurpose());
    }
}
