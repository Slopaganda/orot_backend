package com.slop.orot.domain.headhunt.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 포지션 제안 받기 설정 변경 요청.
 *
 * @param isOpen true면 켜고 false면 끈다
 */
public record HeadhuntSettingRequest(

        @NotNull(message = "제안 받기를 켤지 끌지 보내 주세요.")
        Boolean isOpen
) {
}
