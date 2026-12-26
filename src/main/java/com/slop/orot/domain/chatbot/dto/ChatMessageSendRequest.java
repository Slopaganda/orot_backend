package com.slop.orot.domain.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;

/**
 * 챗봇에게 보내는 질문
 *
 * @param sessionId 이어 쓸 대화방 ID. null이면 새 대화방을 만든다
 * @param content   질문
 * @param purpose   선택한 메뉴의 목적. 미지정·AUTO면 저장된 목적 사용
 */
public record ChatMessageSendRequest(
        Long sessionId,

        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 500, message = "질문은 500자 이하로 입력해 주세요.")
        String content,
        ChatPurpose purpose
) {
    public ChatMessageSendRequest(Long sessionId, String content) {
        this(sessionId, content, null);
    }
}
