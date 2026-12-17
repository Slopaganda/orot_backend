package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;

// [SUB-002] 제출 응답. 익명 번호는 본인에게만 보여 준다.
public record SubmissionSubmitResponse(
        Long submissionId,
        SubmissionStatus status,
        String anonymousNo,
        LocalDateTime submittedAt
) {
    public static SubmissionSubmitResponse from(Submission s) {
        return new SubmissionSubmitResponse(
                s.getSubmissionId(), s.getStatus(), s.getAnonymousNo(), s.getSubmittedAt());
    }
}
