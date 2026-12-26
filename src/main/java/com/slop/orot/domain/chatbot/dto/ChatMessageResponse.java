package com.slop.orot.domain.chatbot.dto;

import com.slop.orot.domain.chatbot.entity.ChatMessage;
import com.slop.orot.domain.chatbot.entity.ChatRole;

import java.time.LocalDateTime;

// 지난 대화의 메시지 하나
public record ChatMessageResponse(Long messageId, ChatRole role, String content, LocalDateTime createdAt) {

    public static ChatMessageResponse from(ChatMessage message) {
        return new ChatMessageResponse(message.getChatMessageId(), message.getRole(), message.getContent(),
                message.getCreatedAt());
    }
}
