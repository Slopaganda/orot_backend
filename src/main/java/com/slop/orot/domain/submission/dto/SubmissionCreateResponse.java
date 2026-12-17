package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;

// [SUB-001] 참여하기 응답. 화면의 남은 시간 표시에 deadlineAt을 쓴다.
public record SubmissionCreateResponse(
        Long submissionId,
        SubmissionStatus status,
        LocalDateTime deadlineAt
) {
    public static SubmissionCreateResponse from(Submission s) {
        return new SubmissionCreateResponse(s.getSubmissionId(), s.getStatus(), s.getDeadlineAt());
    }
}
