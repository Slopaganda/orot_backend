package com.slop.orot.domain.submission.dto;

import jakarta.validation.constraints.Size;

// [SUB-001] 임시저장은 빈 내용도 허용하므로 @NotBlank를 걸지 않는다.
public record SubmissionSaveRequest(
        @Size(max = 20000, message = "풀이는 20000자 이하여야 합니다.")
        String content,

        @Size(max = 20000, message = "AI 사용 내역은 20000자 이하여야 합니다.")
        String aiUsage
) {
}