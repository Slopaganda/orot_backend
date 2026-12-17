package com.slop.orot.domain.submission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// [SUB-002] 제출은 본문이 필수다.
public record SubmissionSubmitRequest(
        @NotBlank(message = "풀이 내용은 필수입니다.")
        @Size(max = 20000, message = "풀이는 20000자 이하여야 합니다.")
        String content,

        @Size(max = 20000, message = "AI 사용 내역은 20000자 이하여야 합니다.")
        String aiUsage
) {
}