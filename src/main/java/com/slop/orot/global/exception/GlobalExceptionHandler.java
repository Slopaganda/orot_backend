package com.slop.orot.global.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldErrors().get(0);

        // 값의 형식이 틀려 바꾸지 못한 경우의 기본 메시지에는 내부 클래스 이름이 들어 있어 그대로 내보내지 않는다.
        String message = fieldError.isBindingFailure()
                ? ErrorCode.INVALID_INPUT.getMessage()
                : fieldError.getDefaultMessage();
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(ErrorCode.INVALID_INPUT.name(), message));
    }

    // 설정한 용량(10MB)을 넘는 업로드는 컨트롤러에 오기 전에 막히므로 여기서 { code, message } 모양으로 바꾼다.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(ErrorCode.ATTACHMENT_TOO_LARGE.getStatus())
                .body(ErrorResponse.of(ErrorCode.ATTACHMENT_TOO_LARGE));
    }
}
