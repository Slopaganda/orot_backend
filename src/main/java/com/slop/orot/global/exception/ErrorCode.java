package com.slop.orot.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    DUPLICATE_BUSINESS_NUMBER(HttpStatus.CONFLICT, "이미 등록된 사업자등록번호입니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INACTIVE_MEMBER(HttpStatus.FORBIDDEN, "탈퇴했거나 비활성화된 계정입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 Refresh Token입니다."),

    PRACTICE_PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 문제를 찾을 수 없습니다."),
    PRACTICE_PROBLEM_EXHAUSTED(HttpStatus.NOT_FOUND, "이 분야와 난이도의 연습 문제를 모두 풀었습니다."),
    PRACTICE_ANSWER_TOO_LONG(HttpStatus.BAD_REQUEST, "답안이 최대 글자 수를 초과했습니다."),
    PRACTICE_SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 풀이를 찾을 수 없습니다."),
    PRACTICE_REGRADE_NOT_ALLOWED(HttpStatus.CONFLICT, "채점에 실패한 풀이만 다시 채점할 수 있습니다.");

    private final HttpStatus status;
    private final String message;
}
