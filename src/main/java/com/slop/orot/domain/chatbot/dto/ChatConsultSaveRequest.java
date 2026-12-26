package com.slop.orot.domain.chatbot.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 끝까지 마친 분야 상담
 *
 * @param sessionId 이어 쓸 대화방 ID. null이면 새 대화방을 만든다
 * @param answers   질문 순서대로 고른 답 3개
 */
public record ChatConsultSaveRequest(
        Long sessionId,

        @NotNull(message = "상담 답변을 보내 주세요.")
        @Size(min = 3, max = 3, message = "상담 답변은 3개여야 합니다.")
        List<@NotNull(message = "상담 답변을 보내 주세요.") @Valid Answer> answers
) {

    /**
     * @param content 고른 보기나 직접 쓴 답
     * @param field   답에 맞는 분야 이름
     */
    public record Answer(
            @NotBlank(message = "상담 답변을 입력해 주세요.")
            @Size(max = 500, message = "상담 답변은 500자 이하로 입력해 주세요.")
            String content,

            @NotNull(message = "분야를 골라 주세요.")
            @Pattern(regexp = "백엔드|프론트엔드|데이터|AI|DevOps|보안", message = "없는 분야입니다.")
            String field
    ) {
    }
}
