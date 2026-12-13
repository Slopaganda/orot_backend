package com.slop.orot.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DuplicateCheckRequest (
        @NotNull(message = "확인할 항목은 필수입니다.")
        DuplicateType type,

        @NotBlank(message = "확인할 값은 필수입니다.")
        @Size(max = 100, message = "확인할 값은 100자 이하여야 합니다.")
        String value
        ) { }
