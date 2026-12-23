package com.slop.orot.domain.submission.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;
import java.util.List;

// [SUB-003] 마이페이지 풀이 상세. 공개·비공개 문제를 함께 다루고 isPublic으로 구분한다(제한 시간이 없으면 공개).
// 비공개 문제는 문제 유출을 막으려고 situation, requirement, content를 null로 준다. 평가 기준은 넣지 않는다.
// participantFeedback은 평가가 끝나기 전이면 null. tags는 문제 상태와 상관없이 주고, 없으면 빈 배열이다.
public record MySubmissionDetailResponse(
        Long submissionId,
        Long problemId,
        @JsonProperty("isPublic") boolean isPublic,
        String problemTitle,
        String companyName,
        List<String> fieldNames,
        List<String> tags,
        LocalDateTime deadlineAt,
        String situation,
        String requirement,
        SubmissionStatus status,
        String content,
        LocalDateTime submittedAt,
        String participantFeedback
) {
    public static MySubmissionDetailResponse from(Submission s, List<String> fieldNames, Evaluation evaluation) {
        Problem problem = s.getProblem();
        boolean isPrivate = problem.getTimeLimitMinutes() != null;
        return new MySubmissionDetailResponse(
                s.getSubmissionId(),
                problem.getProblemId(),
                !isPrivate,
                problem.getTitle(),
                problem.getCompany().getCompanyName(),
                fieldNames,
                problem.getTags().stream().sorted().toList(),
                problem.getDeadlineAt(),
                isPrivate ? null : problem.getSituation(),
                isPrivate ? null : problem.getRequirement(),
                s.getStatus(),
                isPrivate ? null : s.getContent(),
                s.getSubmittedAt(),
                evaluation == null ? null : evaluation.getParticipantFeedback()
        );
    }
}
