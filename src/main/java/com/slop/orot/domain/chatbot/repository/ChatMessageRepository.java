package com.slop.orot.domain.chatbot.repository;

import com.slop.orot.domain.chatbot.entity.ChatMessage;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByChatSession_ChatSessionIdOrderByChatMessageIdDesc(Long chatSessionId, Limit limit);
}
