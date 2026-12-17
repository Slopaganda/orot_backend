package com.slop.orot.global.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = MaxBytesValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxBytes {

    String message() default "허용된 최대 길이를 초과하였습니다.";

    int value();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
