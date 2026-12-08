package com.slop.orot.global.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class MaxBytesValidator implements ConstraintValidator<MaxBytes, String> {

    private int maxBytes;

    @Override
    public void initialize(MaxBytes constraintAnnotation) {
        this.maxBytes = constraintAnnotation.value();
    }

    /**
     * 문자열을 UTF-8로 인코딩했을 때의 바이트 수가 최대값 이하인지 검사한다.
     * null은 @NotBlank가 처리하므로 여기서는 통과시킨다.
     * */
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) return true;

        return value.getBytes(StandardCharsets.UTF_8).length <= maxBytes;
    }
}
