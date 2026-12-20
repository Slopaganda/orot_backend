package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.answerreview.repository.ProblemReviewStats;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.support.EvaluationCriteria;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

/**
 * [MATCH-001, 002] 답안 검토 문제 상세. 위쪽 문제 정보와 왼쪽 통과 답안 목록을 담는다.
 * AI 평가 중이면 passedSubmissions는 빈 배열이다. 참여자 신원은 넣지 않고 익명 번호로만 보여 준다(블라인드 규칙).
 * */
public record AnswerReviewDetailResponse(
        ProblemInfo problem,
        List<PassedSubmission> passedSubmissions
) {
    public record ProblemInfo(
            Long problemId,
            String title,
            List<String> fieldNames,
            String status,
            ReviewState reviewState,
            LocalDateTime deadlineAt,
            long submissionCount,
            Long passCount,
            Long contactCount,
            String situation,
            String requirement,
            Criteria criteria
    ) {
        public static ProblemInfo of(Problem problem, ProblemReviewStats stats, List<String> fieldNames,
                                     EvaluationCriteria criteria) {
            boolean evaluating = stats.reviewState() == ReviewState.EVALUATING;
            return new ProblemInfo(
                    problem.getProblemId(),
                    problem.getTitle(),
                    fieldNames,
                    problem.getStatus().name(),
                    stats.reviewState(),
                    problem.getDeadlineAt(),
                    stats.submissionCount(),
                    evaluating ? null : stats.passCount(),
                    evaluating ? null : stats.contactCount(),
                    problem.getSituation(),
                    problem.getRequirement(),
                    Criteria.from(criteria));
        }
    }

    // 평가 기준을 코드가 나눈 결과. 번호는 AI 평가 결과(API-EVAL-03)의 id와 같은 규칙(R1.., D1..)으로 붙인다.
    public record Criteria(List<CriteriaItem> required, List<CriteriaItem> disqualifying, List<String> guidelines) {
        public static Criteria from(EvaluationCriteria criteria) {
            return new Criteria(
                    IntStream.range(0, criteria.required().size())
                            .mapToObj(i -> new CriteriaItem(EvaluationCriteria.requiredId(i), criteria.required().get(i)))
                            .toList(),
                    IntStream.range(0, criteria.disqualifying().size())
                            .mapToObj(i -> new CriteriaItem(EvaluationCriteria.disqualifyingId(i), criteria.disqualifying().get(i)))
                            .toList(),
                    criteria.guidelines());
        }
    }

    public record CriteriaItem(String id, String item) {
    }

    public record PassedSubmission(
            Long submissionId,
            String anonymousNo,
            LocalDateTime submittedAt,
            LocalDateTime evaluatedAt,
            ContactStatus contactStatus
    ) {
        public static PassedSubmission of(Submission submission, Evaluation evaluation, ContactStatus contactStatus) {
            return new PassedSubmission(
                    submission.getSubmissionId(),
                    submission.getAnonymousNo(),
                    submission.getSubmittedAt(),
                    evaluation == null ? null : evaluation.getEvaluatedAt(),
                    contactStatus);
        }
    }
}
