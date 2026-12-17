package com.slop.orot.domain.evaluation.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;

// 기업용 합격 풀이 목록. 참여자는 익명 번호로만 보여 준다(블라인드 규칙).
public record PassedSubmissionListResponse(
        Long problemId,
        List<Item> submissions
) {
    public record Item(
            Long submissionId,
            String anonymousNo,
            LocalDateTime submittedAt,
            LocalDateTime evaluatedAt
    ) {
        // evaluation은 없을 수 없지만, 없으면 평가 시각만 비운다.
        public static Item from(Submission submission, Evaluation evaluation) {
            return new Item(
                    submission.getSubmissionId(),
                    submission.getAnonymousNo(),
                    submission.getSubmittedAt(),
                    evaluation == null ? null : evaluation.getEvaluatedAt());
        }
    }
}
