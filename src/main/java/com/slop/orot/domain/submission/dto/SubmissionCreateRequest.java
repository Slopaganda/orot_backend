package com.slop.orot.domain.submission.dto;

import jakarta.validation.constraints.NotNull;

// [SUB-001] 참여하기. 마감 시각·상태는 서버가 정하므로 문제 ID만 받는다.
public record SubmissionCreateRequest(
        @NotNull(message = "문제 ID는 필수입니다.")
        Long problemId
) {
}