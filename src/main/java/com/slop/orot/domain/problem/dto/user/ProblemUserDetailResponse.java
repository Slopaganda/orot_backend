package com.slop.orot.domain.problem.dto.user;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 참여자용 문제 상세 응답. 평가 기준(criteria)은 넣지 않는다.
 * 비공개 문제(제한시간 있음)는 상황과 요구사항을 null로 내려준다.
 * 기업 정보를 쓰므로 company를 fetch join으로 가져온 문제에서만 만든다.
 */
public record ProblemUserDetailResponse(
        Long problemId,
        ProblemStatus status,
        String title,
        String situation,
        String requirement,
        List<String> fieldNames,
        List<String> tags,
        LocalDateTime publishedAt,
        LocalDateTime deadlineAt,
        Integer timeLimitMinutes,
        CompanyInfo company,
        boolean bookmarked
) {

    /** 출제 기업 카드에 보여줄 정보 */
    public record CompanyInfo(
            String companyName,
            String imageUrl,
            String industry,
            String introduction
    ) {

        static CompanyInfo from(Company company) {
            return new CompanyInfo(
                    company.getCompanyName(),
                    company.getImageUrl(),
                    company.getIndustry(),
                    company.getIntroduction());
        }
    }

    // bookmarked는 로그인한 참여자가 이 문제를 담았는지다
    public static ProblemUserDetailResponse from(Problem problem, List<String> fieldNames, boolean bookmarked) {
        // 비공개 문제(제한시간 있음)는 상황과 요구사항을 내려주지 않는다
        boolean isPrivate = problem.getTimeLimitMinutes() != null;

        return new ProblemUserDetailResponse(
                problem.getProblemId(),
                problem.getStatus(),
                problem.getTitle(),
                isPrivate ? null : problem.getSituation(),
                isPrivate ? null : problem.getRequirement(),
                fieldNames,
                // 태그는 순서가 없는 Set이라 응답이 흔들리지 않게 정렬해서 내려준다
                problem.getTags().stream().sorted().toList(),
                problem.getPublishedAt(),
                problem.getDeadlineAt(),
                problem.getTimeLimitMinutes(),
                CompanyInfo.from(problem.getCompany()),
                bookmarked);
    }
}
