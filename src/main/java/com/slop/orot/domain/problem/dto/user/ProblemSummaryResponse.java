package com.slop.orot.domain.problem.dto.user;

import com.slop.orot.domain.problem.entity.Problem;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 참여자용 문제 목록의 카드 한 장. 상황, 요구사항, 평가 기준은 넣지 않는다.
 * 기업명과 프로필 이미지를 쓰므로 company를 fetch join으로 가져온 목록에서만 쓴다.
 */
public record ProblemSummaryResponse(
        Long problemId,
        String title,
        String companyName,
        String companyImageUrl,
        List<String> fieldNames,
        List<String> tags,
        LocalDateTime deadlineAt,
        Integer timeLimitMinutes,
        boolean bookmarked
) {

    // bookmarked는 로그인한 참여자가 이 문제를 담았는지다. 로그인하지 않았거나 참여자가 아니면 false
    public static ProblemSummaryResponse from(Problem problem, List<String> fieldNames, boolean bookmarked) {
        return new ProblemSummaryResponse(
                problem.getProblemId(),
                problem.getTitle(),
                problem.getCompany().getCompanyName(),
                problem.getCompany().getImageUrl(),
                fieldNames,
                // 태그는 순서가 없는 Set이라 응답이 흔들리지 않게 정렬해서 내려준다
                problem.getTags().stream().sorted().toList(),
                problem.getDeadlineAt(),
                problem.getTimeLimitMinutes(),
                bookmarked);
    }
}
