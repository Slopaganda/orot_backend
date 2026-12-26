package com.slop.orot.domain.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 챗봇에게 보내는 질문
 *
 * @param sessionId 이어 쓸 대화방 ID. null이면 새 대화방을 만든다
 * @param content   질문
 */
public record ChatMessageSendRequest(
        Long sessionId,

        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 500, message = "질문은 500자 이하로 입력해 주세요.")
        String content
) {
}
