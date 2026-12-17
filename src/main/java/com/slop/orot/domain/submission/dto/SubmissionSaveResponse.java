package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;

// [SUB-001] 임시 저장 응답
public record SubmissionSaveResponse(
        Long submissionId,
        SubmissionStatus status,
        LocalDateTime savedAt
) {
}
