package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 포지션 제안 보내기 요청.
 */
public record OfferSendRequest(

        @NotNull(message = "제안할 인재를 골라 주세요.")
        Long userId,

        @NotBlank(message = "포지션 이름을 적어 주세요.")
        @Size(max = 50, message = "포지션 이름은 50자 이하여야 합니다.")
        String positionName,

        @NotNull(message = "분야를 골라 주세요.")
        Long fieldId,

        @NotNull(message = "고용 형태를 골라 주세요.")
        EmploymentType employmentType,

        @NotBlank(message = "근무지를 적어 주세요.")
        @Size(max = 50, message = "근무지는 50자 이하여야 합니다.")
        String location,

        @NotBlank(message = "메시지를 적어 주세요.")
        @Size(max = 500, message = "메시지는 500자 이하여야 합니다.")
        String message
) {
}
