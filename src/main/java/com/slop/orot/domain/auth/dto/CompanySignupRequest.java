package com.slop.orot.domain.auth.dto;

import com.slop.orot.global.validation.MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.CodePointLength;

import java.time.LocalDate;

public record CompanySignupRequest (
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max=100, message = "이메일은 100자 이하여야 합니다.")
        String email,


        @NotBlank(message = "비밀번호는 필수입니다.")
        @MaxBytes(value = 72, message = "비밀번호가 너무 깁니다. 영문·숫자·특수문자는 72자, 한글은 24자 이내로 입력해 주세요.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$",
                message = "비밀번호는 영문과 숫자를 포함해 8자 이상이어야 합니다.")
        String password,

        @NotBlank(message = "회사명은 필수입니다.")
        @Size(max = 50, message = "회사명은 50자여야 합니다.")
        String companyName,

        @NotBlank(message = "사업자등록번호는 필수입니다.")
        @Pattern(regexp = "^\\d{10}$", message = "사업자등록번호는 하이픈 없이 숫자 10자리여야 합니다.")
        String businessNumber,

        @Size(max = 30, message = "업종은 30자 이하여야 합니다.")
        String industry,

        @CodePointLength(max = 1000, message = "기업 소개는 1000자 이하여야 합니다.")
        String introduction,

        @NotBlank(message = "이메일 인증이 필요합니다.")
        String emailToken,

        @NotBlank(message = "대표자명은 필수입니다.")
        @Size(max = 100, message = "대표자명은 100자 이하여야 합니다.")
        String representativeName,

        @NotNull(message = "개업일자는 필수입니다.")
        @PastOrPresent(message = "개업일자는 오늘 이후일 수 없습니다.")
        LocalDate openingDate
        ) { }
