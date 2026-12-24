package com.slop.orot.domain.village.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 닉네임으로 마을을 찾아가는 요청.
 */
public record VillageVisitRequest(
        @NotBlank(message = "닉네임은 필수입니다.")
        String nickname
) {
}
