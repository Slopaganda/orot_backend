package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;

// 기업용 평가 상세. 항목별 판정과 인용, 상세 요약을 담는다. 참여자 신원은 넣지 않고, 자유 문장의 신원 정보는 평가 모델이 가린다(블라인드 규칙).
public record CompanyEvaluationResponse(
        Long submissionId,
        String anonymousNo,
        LocalDateTime submittedAt,
        EvaluationStatus status,
        Boolean passed,
        String companySummary,
        List<RequiredItem> required,
        List<DisqualifyingItem> disqualifying,
        String modelName,
        LocalDateTime evaluatedAt
) {
    public static CompanyEvaluationResponse from(Submission submission, Evaluation evaluation,
                                                 EvaluationDetails details) {
        return new CompanyEvaluationResponse(
                submission.getSubmissionId(),
                submission.getAnonymousNo(),
                submission.getSubmittedAt(),
                evaluation.getStatus(),
                evaluation.getPassed(),
                evaluation.getSummary(),
                details == null || details.required() == null ? List.of() : details.required(),
                details == null || details.disqualifying() == null ? List.of() : details.disqualifying(),
                evaluation.getModelName(),
                evaluation.getEvaluatedAt());
    }

}
