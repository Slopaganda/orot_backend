package com.slop.orot.domain.user.dto;

import jakarta.validation.constraints.NotNull;

/**
 * [USER-004] 이메일 제공 동의 변경 요청. true면 (다시) 동의, false면 철회.
 *
 * @param agreed 동의 여부 (빠지면 400)
 * */
public record EmailConsentUpdateRequest(
        @NotNull(message = "동의 여부는 필수입니다.")
        Boolean agreed
) { }
