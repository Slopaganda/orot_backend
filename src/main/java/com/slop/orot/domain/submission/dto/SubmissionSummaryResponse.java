package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;
import java.util.List;

// [SUB-003] 내 풀이 목록의 한 줄. 본문·첨부는 넣지 않는다.
// problem과 company를 fetch join으로 가져온 목록에서만 쓴다(problemTitle, companyName 때문).
// fieldNames는 서비스에서 목록의 문제들을 한 번에 조회해 넘긴다.
public record SubmissionSummaryResponse(
        Long submissionId,
        Long problemId,
        String problemTitle,
        String companyName,
        List<String> fieldNames,
        SubmissionStatus status,
        boolean expired,
        LocalDateTime deadlineAt,
        LocalDateTime submittedAt
) {
    public static SubmissionSummaryResponse from(Submission s, List<String> fieldNames, LocalDateTime now) {
        return new SubmissionSummaryResponse(
                s.getSubmissionId(),
                s.getProblem().getProblemId(),
                s.getProblem().getTitle(),
                s.getProblem().getCompany().getCompanyName(),
                fieldNames,
                s.getStatus(),
                s.getStatus() == SubmissionStatus.DRAFT && s.isDeadlinePassed(now),
                s.getDeadlineAt(),
                s.getSubmittedAt()
        );
    }
}