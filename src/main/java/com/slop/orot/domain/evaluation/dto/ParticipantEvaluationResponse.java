package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;

import java.time.LocalDateTime;

// 참여자 본인용 평가 결과. 기업용 요약과 항목 판정은 넣지 않는다.
// status: PENDING(평가 전·평가 중), DONE, INVALID(검토에서 걸림), FAILED(평가 오류)
public record ParticipantEvaluationResponse(
        Long submissionId,
        EvaluationStatus status,
        Boolean passed,
        String participantFeedback,
        LocalDateTime evaluatedAt
) {
    public static ParticipantEvaluationResponse pending(Long submissionId) {
        return new ParticipantEvaluationResponse(submissionId, EvaluationStatus.PENDING, null, null, null);
    }

    public static ParticipantEvaluationResponse from(Long submissionId, Evaluation evaluation) {
        return new ParticipantEvaluationResponse(
                submissionId,
                evaluation.getStatus(),
                evaluation.getPassed(),
                evaluation.getParticipantFeedback(),
                evaluation.getEvaluatedAt());
    }
}
