package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.answerreview.entity.FavoriteSubmission;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 관심 풀이 모아 보기 응답. 여러 문제에서 담은 풀이를 최근에 담은 순서로 돌려준다.
 * 참여자 신원은 넣지 않고 익명 번호로만 보여 준다(블라인드 규칙).
 * */
public record FavoriteSubmissionListResponse(
        List<Item> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public record Item(
            Long problemId,
            String problemTitle,
            List<String> fieldNames,
            Long submissionId,
            String anonymousNo,
            LocalDateTime submittedAt,
            LocalDateTime favoritedAt,
            ContactStatus contactStatus
    ) {
        public static Item of(FavoriteSubmission favorite, List<String> fieldNames, ContactStatus contactStatus) {
            Submission submission = favorite.getSubmission();
            Problem problem = submission.getProblem();
            return new Item(
                    problem.getProblemId(),
                    problem.getTitle(),
                    fieldNames,
                    submission.getSubmissionId(),
                    submission.getAnonymousNo(),
                    submission.getSubmittedAt(),
                    favorite.getCreatedAt(),
                    contactStatus);
        }
    }
}
