package com.slop.orot.domain.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.CodePointLength;

/**
 * 내 기업 정보 저장 요청. 처음 저장할 때와 수정할 때 모두 두 값을 함께 보낸다.
 */
public record CompanyProfileUpdateRequest(
        @NotBlank(message = "산업 분야는 필수입니다.")
        @Size(max = 30, message = "산업 분야는 30자 이하여야 합니다.")
        String industry,

        @NotBlank(message = "기업 소개는 필수입니다.")
        @CodePointLength(max = 1000, message = "기업 소개는 1000자 이하여야 합니다.")
        String introduction
) { }
