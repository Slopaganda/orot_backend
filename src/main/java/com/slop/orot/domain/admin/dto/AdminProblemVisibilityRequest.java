package com.slop.orot.domain.admin.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;

/**
 * 문제 숨김·해제 요청. 사유는 검증만 하고 아직 저장하지 않는다.
 *
 * @param visible false면 숨김, true면 해제
 * @param reason  처리 사유, 500자 이내
 */
public record AdminProblemVisibilityRequest(
        @NotNull(message = "숨김 여부를 선택해 주세요.")
        Boolean visible,

        @CodePointLength(max = 500, message = "사유는 500자 이내로 입력해 주세요.")
        String reason
) {
    /**
     * 공백만 적은 사유를 거절한다.
     *
     * @return 사유에 글자가 있으면 true
     */
    @AssertTrue(message = "사유를 입력해 주세요.")
    public boolean isReasonPresent() {
        return reason != null && !reason.replace("\u0000", "").strip().isEmpty();
    }
}