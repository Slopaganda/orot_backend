package com.slop.orot.domain.chatbot.repository;

import com.slop.orot.domain.chatbot.entity.ChatSession;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    // 본인의 대화방만 찾는다
    Optional<ChatSession> findByChatSessionIdAndUser_UserId(Long chatSessionId, Long userId);

    List<ChatSession> findByUser_UserIdOrderByChatSessionIdDesc(Long userId, Limit limit);
}
