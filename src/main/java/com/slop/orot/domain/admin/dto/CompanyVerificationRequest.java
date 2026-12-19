package com.slop.orot.domain.admin.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;
import org.springframework.util.StringUtils;

public record CompanyVerificationRequest(
        @NotNull(message = "처리 결과를 선택해 주세요.")
        VerificationDecision decision,

        @CodePointLength(max = 500, message = "사유는 500자 이내로 입력해 주세요.")
        String reason
) {
    @AssertTrue(message = "반려 사유를 입력해 주세요.")
    public boolean isReasonValid() {
        return decision != VerificationDecision.REJECT ||
                (reason != null && !reason.trim().isEmpty());
    }
}
