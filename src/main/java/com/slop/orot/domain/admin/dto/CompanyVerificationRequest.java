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
    // 검증과 저장이 같은 기준을 쓰도록 사유 정규화를 여기 한 곳에 둔다.
    // strip()은 NUL을 지우지 않아서 먼저 없앤다.
    public String normalizedReason() {
        if (reason == null) {
            return null;
        }
        String cleaned = reason.replace("\u0000", "").strip();
        return cleaned.isEmpty() ? null : cleaned;
    }

    @AssertTrue(message = "반려 사유를 입력해 주세요.")
    public boolean isReasonValid() {
        return decision != VerificationDecision.REJECT || normalizedReason() != null;
    }
}
