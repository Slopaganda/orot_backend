package com.slop.orot.domain.company.dto;

import com.slop.orot.domain.company.entity.Company;
import org.springframework.util.StringUtils;

/**
 * 화면에 보여 줄 인증 상태. DB에 저장하지 않는다.
 * DB에는 미신청 상태가 따로 없어, PENDING을 산업 분야와 기업 소개가 채워졌는지로 나눈다.
 */
public enum VerificationStatus {
    NOT_REQUESTED,  // 가입만 함
    PENDING,        // 심사 중
    APPROVED,       // 승인
    REJECTED;       // 반려

    public static VerificationStatus from(Company company) {
        return switch (company.getProcessStatus()) {
            case APPROVED -> APPROVED;
            case REJECTED -> REJECTED;
            case PENDING -> isFilled(company) ? PENDING : NOT_REQUESTED;
        };
    }

    // 인증 신청에 필요한 두 항목이 모두 채워졌는지
    private static boolean isFilled(Company company) {
        return StringUtils.hasText(company.getIndustry())
                && StringUtils.hasText(company.getIntroduction());
    }
}
