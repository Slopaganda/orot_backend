package com.slop.orot.domain.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatSessionRenameRequest(
        @NotBlank(message = "대화 제목을 입력해 주세요.")
        @Size(max = 50, message = "대화 제목은 50자 이하로 입력해 주세요.") String title) {
}
