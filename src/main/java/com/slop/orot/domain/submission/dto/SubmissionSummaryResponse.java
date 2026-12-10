package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;

// [SUB-003] 내 풀이 목록의 한 줄. 본문·첨부는 넣지 않는다.
// problem을 fetch join으로 가져온 목록에서만 쓴다(problemTitle 때문).
public record SubmissionSummaryResponse(
        Long submissionId,
        Long problemId,
        String problemTitle,
        SubmissionStatus status,
        boolean expired,
        LocalDateTime deadlineAt,
        LocalDateTime submittedAt
) {
    public static SubmissionSummaryResponse from(Submission s, LocalDateTime now) {
        return new SubmissionSummaryResponse(
                s.getSubmissionId(),
                s.getProblem().getProblemId(),
                s.getProblem().getTitle(),
                s.getStatus(),
                s.getStatus() == SubmissionStatus.DRAFT && now.isAfter(s.getDeadlineAt()),
                s.getDeadlineAt(),
                s.getSubmittedAt()
        );
    }
}