package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.member.entity.MemberStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.CodePointLength;

/**
 * 회원 상태 변경 요청. 사유는 검증만 하고 아직 저장하지 않는다.
 *
 * @param status ACTIVE 또는 SUSPENDED
 * @param reason 처리 사유, 500자 이내
 */
public record AdminMemberStatusRequest(
        @NotNull(message = "변경할 상태를 선택해 주세요.")
        MemberStatus status,

        @CodePointLength(max = 500, message = "사유는 500자 이내로 입력해 주세요.")
        String reason
) {
    /**
     * 탈퇴 상태로는 바꿀 수 없다.
     *
     * @return 상태가 INACTIVE가 아니면 true
     */
    @AssertTrue(message = "활성 또는 비활성만 선택할 수 있습니다.")
    public boolean isStatusAllowed() {
        return status != MemberStatus.INACTIVE;
    }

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