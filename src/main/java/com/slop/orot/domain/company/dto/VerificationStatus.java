package com.slop.orot.domain.company.dto;

import com.slop.orot.domain.company.entity.Company;

/**
 * 화면에 보여 줄 인증 상태. DB에 저장하지 않는다.
 * 가입을 마친 기업은 산업 분야와 기업 소개가 비어 있어도 심사 중(PENDING)이다.
 */
public enum VerificationStatus {
    NOT_REQUESTED,  // 미신청. 지금은 from()이 돌려주지 않는다
    PENDING,        // 심사 중
    APPROVED,       // 승인
    REJECTED;       // 반려

    public static VerificationStatus from(Company company) {
        return switch (company.getProcessStatus()) {
            case APPROVED -> APPROVED;
            case REJECTED -> REJECTED;
            case PENDING -> PENDING;
        };
    }
}
