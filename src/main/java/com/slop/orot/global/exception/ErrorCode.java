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
    LOGIN_ROLE_MISMATCH(HttpStatus.FORBIDDEN, "선택한 회원 유형과 다른 계정입니다. 개인·기업 회원을 확인해 주세요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 Refresh Token입니다."),

    COMPANY_NOT_FOUND(HttpStatus.NOT_FOUND, "기업 정보를 찾을 수 없습니다."),
    PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 문제를 찾을 수 없습니다."),
    COMPANY_NOT_APPROVED(HttpStatus.FORBIDDEN, "승인된 기업만 문제를 출제할 수 있습니다."),
    PROBLEM_NOT_EDITABLE(HttpStatus.CONFLICT, "임시 저장 상태의 문제만 수정할 수 있습니다."),
    FIELD_NOT_FOUND(HttpStatus.BAD_REQUEST, "존재하지 않는 분야입니다."),
    PROBLEM_INCOMPLETE(HttpStatus.BAD_REQUEST, "게시하려면 문제 상황, 요구사항, 평가 기준, 마감일, 분야, 태그를 모두 입력해야 합니다."),

    PRACTICE_PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 문제를 찾을 수 없습니다."),
    PRACTICE_PROBLEM_EXHAUSTED(HttpStatus.NOT_FOUND, "이 분야와 난이도의 연습 문제를 모두 풀었습니다."),
    PRACTICE_ANSWER_TOO_LONG(HttpStatus.BAD_REQUEST, "답안이 최대 글자 수를 초과했습니다."),
    PRACTICE_SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 풀이를 찾을 수 없습니다."),
    PRACTICE_REGRADE_NOT_ALLOWED(HttpStatus.CONFLICT, "채점에 실패한 풀이만 다시 채점할 수 있습니다."),

    ANONYMOUS_NO_GENERATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "익명 번호를 만들지 못했습니다. 잠시 후 다시 제출해 주세요.");

    private final HttpStatus status;
    private final String message;
}
