package com.slop.orot.domain.company.dto;

import com.slop.orot.domain.company.entity.Company;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationStatusTest {

    @Test
    @DisplayName("산업 분야와 기업 소개를 비우고 가입해도 심사 중이다")
    void blankProfileIsPending() {
        Company company = Company.builder().companyName("기업").businessNumber("1234567890").build();

        assertThat(VerificationStatus.from(company)).isEqualTo(VerificationStatus.PENDING);
    }

    @Test
    @DisplayName("승인·반려된 기업은 그 상태를 그대로 보여 준다")
    void processedStatusIsKept() {
        Company company = Company.builder().companyName("기업").businessNumber("1234567890").build();

        company.approve(null);
        assertThat(VerificationStatus.from(company)).isEqualTo(VerificationStatus.APPROVED);

        company.reject("사유");
        assertThat(VerificationStatus.from(company)).isEqualTo(VerificationStatus.REJECTED);
    }
}
