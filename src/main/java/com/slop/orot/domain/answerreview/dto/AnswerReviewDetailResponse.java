package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.answerreview.repository.ProblemReviewStats;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.support.EvaluationCriteria;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;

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

    // 평가 기준을 코드가 나눈 세 덩어리(필수, 탈락, 애매할 때 지침). 줄로 쪼개거나 번호를 붙이지 않고 원문 그대로 준다.
    public record Criteria(String required, String disqualifying, String guidelines) {
        public static Criteria from(EvaluationCriteria criteria) {
            return new Criteria(criteria.required(), criteria.disqualifying(), criteria.guidelines());
        }
    }

    public record PassedSubmission(
            Long submissionId,
            String anonymousNo,
            LocalDateTime submittedAt,
            LocalDateTime evaluatedAt,
            ContactStatus contactStatus,
            boolean favorite
    ) {
        public static PassedSubmission of(Submission submission, Evaluation evaluation, ContactStatus contactStatus,
                                          boolean favorite) {
            return new PassedSubmission(
                    submission.getSubmissionId(),
                    submission.getAnonymousNo(),
                    submission.getSubmittedAt(),
                    evaluation == null ? null : evaluation.getEvaluatedAt(),
                    contactStatus,
                    favorite);
        }
    }
}
