package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.evaluation.support.SchoolNameMasker;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;

// 기업용 평가 상세. 항목별 판정과 인용, 상세 요약을 담는다. 참여자 신원은 넣지 않고, 자유 문장의 학교 이름은 가린다(블라인드 규칙).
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
                SchoolNameMasker.mask(evaluation.getSummary()),
                details == null || details.required() == null ? List.of()
                        : details.required().stream().map(CompanyEvaluationResponse::mask).toList(),
                details == null || details.disqualifying() == null ? List.of()
                        : details.disqualifying().stream().map(CompanyEvaluationResponse::mask).toList(),
                evaluation.getModelName(),
                evaluation.getEvaluatedAt());
    }

    // 답안에서 옮긴 인용과 판단 이유에서 학교 이름을 가린다. 항목 내용은 기업이 쓴 기준이라 그대로 둔다.
    private static RequiredItem mask(RequiredItem item) {
        return new RequiredItem(item.id(), item.item(), item.met(),
                SchoolNameMasker.mask(item.quote()), SchoolNameMasker.mask(item.reason()));
    }

    private static DisqualifyingItem mask(DisqualifyingItem item) {
        return new DisqualifyingItem(item.id(), item.item(), item.triggered(),
                SchoolNameMasker.mask(item.quote()), SchoolNameMasker.mask(item.reason()));
    }
}
