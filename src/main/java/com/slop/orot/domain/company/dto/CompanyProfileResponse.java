package com.slop.orot.domain.company.dto;

import com.slop.orot.domain.company.entity.Company;

import java.time.LocalDateTime;

/**
 * 기업이 자기 정보를 조회하거나 저장했을 때 받는 응답.
 * 가입 일시를 회원에서 읽으므로 트랜잭션 안에서 만든다.
 */
public record CompanyProfileResponse(
        String companyName,
        String businessNumber,
        LocalDateTime joinedAt,
        String industry,
        String introduction,
        String imageUrl,
        VerificationStatus verificationStatus
) {

    public static CompanyProfileResponse from(Company company) {
        return new CompanyProfileResponse(
                company.getCompanyName(),
                company.getBusinessNumber(),
                company.getMember().getCreatedAt(),
                company.getIndustry(),
                company.getIntroduction(),
                company.getImageUrl(),
                VerificationStatus.from(company));
    }
}
