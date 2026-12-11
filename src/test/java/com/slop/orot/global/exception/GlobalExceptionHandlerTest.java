package com.slop.orot.global.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();

    @Test
    @DisplayName("검증에 걸리면 그 필드에 적어 둔 메시지를 돌려준다")
    void handleValidation_returnsFieldMessage() {
        FieldError fieldError = new FieldError("request", "size", 0, false, null, null,
                "페이지 크기는 1 이상이어야 합니다.");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleValidation(exceptionOf(fieldError));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo("페이지 크기는 1 이상이어야 합니다.");
    }

    @Test
    @DisplayName("값의 형식이 틀리면 내부 클래스 이름이 든 메시지 대신 기본 메시지를 돌려준다")
    void handleValidation_bindingFailure_returnsDefaultMessage() {
        FieldError fieldError = new FieldError("request", "difficulty", "EASY", true, null, null,
                "Failed to convert value of type 'java.lang.String' to required type 'com.slop.orot.domain.practice.entity.Difficulty'");

        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleValidation(exceptionOf(fieldError));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().message()).isEqualTo("입력값이 올바르지 않습니다.");
    }

    private static MethodArgumentNotValidException exceptionOf(FieldError fieldError) {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(fieldError);

        return new MethodArgumentNotValidException((MethodParameter) null, bindingResult);
    }
}
