package com.slop.orot.domain.chatbot.repository;

import com.slop.orot.domain.chatbot.entity.ChatSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    // 본인의 대화방만 찾는다
    Optional<ChatSession> findByChatSessionIdAndUser_UserId(Long chatSessionId, Long userId);

    // 질문과 답변을 저장하는 동안 대화방을 잠근다. 같은 대화방에 동시에 저장해도 질문과 답변이 섞이지 않는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ChatSession s where s.chatSessionId = :chatSessionId and s.user.userId = :userId")
    Optional<ChatSession> findOwnForUpdate(@Param("chatSessionId") Long chatSessionId, @Param("userId") Long userId);

    List<ChatSession> findByUser_UserIdOrderByChatSessionIdDesc(Long userId, Limit limit);
}
