package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;
import java.util.List;

// [SUB-001, 002, 003] 참여자 본인용 상세 응답. 기업용 응답은 따로 만든다(블라인드 규칙).
// expired: 마감이 지났는데 아직 DRAFT인 풀이. 자동 마감(PROB-007) 전이라 status는 DB 값 그대로 둔다.
public record SubmissionResponse(
        Long submissionId,
        Long problemId,
        SubmissionStatus status,
        boolean expired,
        String content,
        String aiUsage,
        String anonymousNo,
        LocalDateTime deadlineAt,
        LocalDateTime submittedAt,
        LocalDateTime updatedAt,
        EvaluationStatus evaluationStatus,
        List<AttachmentResponse> attachments
) {
    // evaluation은 평가가 시작되기 전이면 null
    public static SubmissionResponse from(Submission s, Evaluation evaluation,
                                          List<SubmissionFile> files, LocalDateTime now) {
        return new SubmissionResponse(
                s.getSubmissionId(),
                s.getProblem().getProblemId(),
                s.getStatus(),
                s.getStatus() == SubmissionStatus.DRAFT && now.isAfter(s.getDeadlineAt()),
                s.getContent(),
                s.getAiUsage(),
                s.getAnonymousNo(),
                s.getDeadlineAt(),
                s.getSubmittedAt(),
                s.getUpdatedAt(),
                evaluation == null ? null : evaluation.getStatus(),
                files.stream().map(AttachmentResponse::from).toList()
        );
    }
}