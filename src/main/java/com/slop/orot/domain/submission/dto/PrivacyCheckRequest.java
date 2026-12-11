package com.slop.orot.domain.submission.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// [SUB-002] 제출 전에 본문과 AI 사용 내역에 개인정보가 있는지 검사한다.
public record PrivacyCheckRequest(
        @NotNull(message = "풀이 내용은 필수입니다.")
        @Size(max = 20000, message = "풀이는 20000자 이하여야 합니다.")
        String content,

        @Size(max = 20000, message = "AI 사용 내역은 20000자 이하여야 합니다.")
        String aiUsage
) {
}