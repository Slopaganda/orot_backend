package com.slop.orot.domain.village.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 내 마을 비공개 설정 요청. true면 비공개, false면 공개.
 */
public record VillagePrivacyRequest(
        @NotNull(message = "비공개 여부는 필수입니다.")
        Boolean isPrivate
) {
}
