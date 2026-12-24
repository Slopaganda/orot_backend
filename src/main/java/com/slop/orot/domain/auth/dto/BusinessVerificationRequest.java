package com.slop.orot.domain.auth.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record BusinessVerificationRequest(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email @Size(max = 100) String email,
        @NotBlank(message = "이메일 인증이 필요합니다.") String emailToken,
        @NotBlank(message = "기업명은 필수입니다.")
        @Size(max = 50) String companyName,
        @NotBlank(message = "사업자등록번호는 필수입니다.")
        @Pattern(regexp = "^[0-9]{10}$", message = "사업자등록번호는 숫자 10자리여야 합니다.") String businessNumber,
        @NotBlank(message = "대표자명은 필수입니다.")
        @Size(max = 100) String representativeName,
        @NotNull(message = "개업일자는 필수입니다.")
        @PastOrPresent(message = "개업일자는 오늘 이후일 수 없습니다.") LocalDate openingDate
) { }
