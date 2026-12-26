package com.slop.orot.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통 에러
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),

    // 회원가입 에러
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    DUPLICATE_BUSINESS_NUMBER(HttpStatus.CONFLICT, "이미 등록된 사업자등록번호입니다."),
    BUSINESS_NUMBER_INVALID(HttpStatus.BAD_REQUEST, "사업자등록번호가 올바르지 않습니다."),
    BUSINESS_INFORMATION_MISMATCH(HttpStatus.BAD_REQUEST, "사업자 정보가 국세청 정보와 일치하지 않습니다."),
    BUSINESS_NOT_ACTIVE(HttpStatus.BAD_REQUEST, "휴업 또는 폐업한 사업자는 가입할 수 없습니다."),
    BUSINESS_VERIFICATION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "사업자 확인 서비스를 이용할 수 없습니다. 잠시 후 다시 시도해 주세요."),

    // 로그인 에러
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INACTIVE_MEMBER(HttpStatus.FORBIDDEN, "탈퇴했거나 비활성화된 계정입니다."),
    LOGIN_ROLE_MISMATCH(HttpStatus.FORBIDDEN, "선택한 회원 유형과 다른 계정입니다. 개인·기업 회원을 확인해 주세요."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "비밀번호가 올바르지 않습니다."),
    PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "새 비밀번호는 현재 비밀번호와 달라야 합니다."),
    PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST, "새 비밀번호와 확인 값이 일치하지 않습니다."),
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "재설정 링크가 만료되었거나 올바르지 않습니다. 다시 요청해 주세요."),

    PASSWORD_NOT_SET(HttpStatus.CONFLICT, "비밀번호가 없는 계정입니다. 비밀번호 재설정으로 먼저 만들어 주세요."),

    // 소셜 로그인 에러
    SOCIAL_SIGNUP_EXPIRED(HttpStatus.BAD_REQUEST, "소셜 로그인 정보가 만료되었습니다. 다시 로그인해 주세요."),
    SOCIAL_EMAIL_MISMATCH(HttpStatus.BAD_REQUEST, "소셜 서비스에서 받은 이메일만 사용할 수 있습니다."),
    SOCIAL_ALREADY_LINKED(HttpStatus.CONFLICT, "이미 연결된 소셜 계정이 있습니다."),

    // 인증, 권한 에러
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 Refresh Token입니다."),

    // Email 인증 에러
    EMAIL_SEND_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "인증번호를 너무 자주 요청했습니다. 잠시 후 다시 시도해 주세요."),
    EMAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "인증 메일을 보내지 못했습니다. 잠시 후 다시 시도해 주세요."),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 만료되었습니다. 인증번호를 다시 받아 주세요."),
    EMAIL_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 올바르지 않습니다."),
    EMAIL_CODE_ATTEMPTS_EXCEEDED(HttpStatus.BAD_REQUEST, "인증번호를 여러 번 잘못 입력했습니다. 인증번호를 다시 받아 주세요."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "이메일 인증이 필요합니다."),

    // 기업 에러
    COMPANY_NOT_FOUND(HttpStatus.NOT_FOUND, "기업 정보를 찾을 수 없습니다."),
    COMPANY_NOT_APPROVED(HttpStatus.FORBIDDEN, "승인된 기업만 문제를 출제할 수 있습니다."),
    COMPANY_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "기업 이미지는 jpg, png, webp 파일만 가능합니다."),
    COMPANY_UNDER_REVIEW(HttpStatus.CONFLICT, "심사 중에는 기업 정보를 수정할 수 없습니다."),

    // 문제 출제 에러
    PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 문제를 찾을 수 없습니다."),
    PROBLEM_NOT_EDITABLE(HttpStatus.CONFLICT, "임시 저장 상태의 문제만 수정할 수 있습니다."),
    PROBLEM_INCOMPLETE(HttpStatus.BAD_REQUEST, "게시하려면 문제 상황, 요구사항, 평가 기준, 마감일, 분야, 태그를 모두 입력해야 합니다."),
    FIELD_NOT_FOUND(HttpStatus.BAD_REQUEST, "존재하지 않는 분야입니다."),
    PROBLEM_ANALYSIS_FAILED(HttpStatus.BAD_GATEWAY, "분야와 태그를 추천하지 못했습니다. 직접 입력해 주세요."),

    PRACTICE_PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 문제를 찾을 수 없습니다."),
    PRACTICE_PROBLEM_EXHAUSTED(HttpStatus.NOT_FOUND, "이 분야와 난이도의 연습 문제를 모두 풀었습니다."),
    PRACTICE_ANSWER_TOO_LONG(HttpStatus.BAD_REQUEST, "답안이 최대 글자 수를 초과했습니다."),
    PRACTICE_SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "연습 풀이를 찾을 수 없습니다."),
    PRACTICE_REGRADE_NOT_ALLOWED(HttpStatus.CONFLICT, "채점에 실패한 풀이만 다시 채점할 수 있습니다."),
    PRACTICE_PROBLEM_HAS_SUBMISSIONS(HttpStatus.CONFLICT, "제출한 풀이가 있는 연습 문제는 수정할 수 없습니다."),
    PRACTICE_PROBLEM_NOT_EDITABLE(HttpStatus.CONFLICT, "확인이 필요한 상태의 연습 문제만 수정할 수 있습니다."),

    // submission
    SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "풀이를 찾을 수 없습니다."),
    PROBLEM_NOT_OPEN(HttpStatus.CONFLICT, "모집 중이고 마감 전인 문제만 참여할 수 있습니다."),
    SUBMISSION_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 참여한 문제입니다."),
    SUBMISSION_DEADLINE_PASSED(HttpStatus.CONFLICT, "제출 마감 시각이 지났습니다."),
    SUBMISSION_NOT_EDITABLE(HttpStatus.CONFLICT, "작성 중인 풀이만 수정할 수 있습니다."),
    SUBMISSION_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "이미 제출한 풀이입니다."),
    SUBMISSION_NOT_CANCELABLE(HttpStatus.CONFLICT, "작성 중이거나 제출한 풀이만 취소할 수 있습니다."),
    SUBMISSION_CANCELED(HttpStatus.CONFLICT, "취소한 풀이는 열 수 없습니다."),
    // Spring 7에서 UNPROCESSABLE_ENTITY가 deprecated. IDE에서 UNPROCESSABLE_CONTENT가 없으면 UNPROCESSABLE_ENTITY로.
    PRIVACY_DETECTED(HttpStatus.UNPROCESSABLE_CONTENT, "풀이에 개인정보가 포함되어 있습니다. 개인정보 검토 결과를 확인해 수정해 주세요."),

    // submission 첨부 (최후 우선순위 때 추가해도 됨)
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "첨부 파일을 찾을 수 없습니다."),
    ATTACHMENT_EMPTY(HttpStatus.BAD_REQUEST, "빈 파일은 첨부할 수 없습니다."),
    ATTACHMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "첨부 파일은 10MB 이하여야 합니다."),
    ATTACHMENT_INVALID_TYPE(HttpStatus.BAD_REQUEST, "첨부할 수 없는 파일 형식입니다."),
    ATTACHMENT_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "첨부 파일은 최대 5개까지 올릴 수 있습니다."),
    ATTACHMENT_STORAGE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "파일 저장에 실패했습니다."),
    PRACTICE_GENERATION_FAILED(HttpStatus.BAD_GATEWAY, "연습 문제를 만들지 못했습니다. 잠시 후 다시 시도해 주세요."),

    // statistics
    GROWTH_SUMMARY_NOT_READY(HttpStatus.CONFLICT, "성장 요약을 만들기 위한 정상 평가 횟수가 부족합니다."),
    GROWTH_SUMMARY_DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "성장 요약은 하루에 한 번 생성할 수 있습니다."),
    GROWTH_SUMMARY_IN_PROGRESS(HttpStatus.CONFLICT, "성장 요약을 생성 중입니다. 잠시 후 다시 확인해 주세요."),
    GROWTH_SUMMARY_FAILED(HttpStatus.BAD_GATEWAY, "성장 요약을 생성하지 못했습니다. 기존 요약은 유지됩니다. 다시 시도해 주세요."),

    // evaluation
    EVALUATION_NOT_FOUND(HttpStatus.NOT_FOUND, "평가 결과를 찾을 수 없습니다."),

    // answer review
    CONTACT_REQUEST_TOO_EARLY(HttpStatus.CONFLICT, "아직 연락처를 다시 요청할 수 없습니다."),
    CONTACT_COMPANY_NOT_APPROVED(HttpStatus.FORBIDDEN, "승인된 기업만 연락처를 요청할 수 있습니다."),
    FAVORITE_COMPANY_NOT_APPROVED(HttpStatus.FORBIDDEN, "승인된 기업만 관심 풀이를 담을 수 있습니다."),

    // chatbot
    CHAT_SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "대화를 찾을 수 없습니다."),
    CHATBOT_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "지금 질문이 많아 답하기 어려워요. 잠시 후 다시 물어봐 주세요."),
    CHATBOT_ANSWER_FAILED(HttpStatus.BAD_GATEWAY, "지금은 답을 가져오지 못했어요. 잠시 뒤에 다시 물어봐 주세요."),

    // village
    ITEM_NOT_FOUND(HttpStatus.BAD_REQUEST, "없는 아이템입니다."),
    VILLAGE_OUT_OF_BOUNDS(HttpStatus.BAD_REQUEST, "땅 밖에는 아이템을 놓을 수 없습니다."),
    VILLAGE_POSITION_TAKEN(HttpStatus.BAD_REQUEST, "이미 아이템이 있는 칸입니다."),
    VILLAGE_FULL(HttpStatus.BAD_REQUEST, "아이템을 놓을 빈칸이 없습니다."),
    VILLAGE_NOT_ENOUGH_POINT(HttpStatus.BAD_REQUEST, "포인트가 부족합니다."),
    VILLAGE_ITEM_MISMATCH(HttpStatus.BAD_REQUEST, "보낸 아이템이 내 마을의 아이템과 다릅니다."),
    VILLAGE_INVALID_DIRECTION(HttpStatus.BAD_REQUEST, "아이템의 방향이 올바르지 않습니다."),
    VILLAGE_VERSION_CONFLICT(HttpStatus.CONFLICT, "다른 곳에서 마을이 바뀌었습니다. 새로 불러온 뒤 다시 시도해 주세요."),
    VILLAGE_OWNER_NOT_FOUND(HttpStatus.NOT_FOUND, "그 닉네임을 쓰는 회원이 없습니다."),
    VILLAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "구경할 마을이 없습니다."),
    VILLAGE_PRIVATE(HttpStatus.FORBIDDEN, "비공개 마을입니다."),

    // headhunt
    HEADHUNT_COMPANY_NOT_APPROVED(HttpStatus.FORBIDDEN, "승인된 기업만 포지션 제안을 이용할 수 있습니다."),
    TALENT_NOT_FOUND(HttpStatus.NOT_FOUND, "인재를 찾을 수 없습니다."),
    HEADHUNT_OFFER_NOT_FOUND(HttpStatus.NOT_FOUND, "제안을 찾을 수 없습니다."),
    HEADHUNT_OFFER_EXPIRED(HttpStatus.CONFLICT, "답변 기한이 지난 제안입니다."),
    HEADHUNT_OFFER_UNAVAILABLE(HttpStatus.CONFLICT, "제안한 기업이 활동하지 않아 수락할 수 없습니다."),

    // admin
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리된 요청입니다."),
    WITHDRAWN_MEMBER(HttpStatus.CONFLICT, "탈퇴한 회원의 상태는 변경할 수 없습니다."),
    ADMIN_TARGET_FORBIDDEN(HttpStatus.FORBIDDEN, "관리자 계정은 변경할 수 없습니다."),
    CANCELED_PROBLEM(HttpStatus.CONFLICT, "취소됐거나 임시 저장 상태인 문제는 숨김 처리할 수 없습니다."),
    COMPANY_NOT_REQUESTED(HttpStatus.CONFLICT, "승인을 신청하지 않은 기업입니다."),
    NOT_FAILED(HttpStatus.CONFLICT, "실패한 평가만 다시 실행할 수 있습니다."),
    PROBLEM_NOT_EVALUABLE(HttpStatus.CONFLICT, "진행 중이거나 마감된 문제의 평가만 다시 실행할 수 있습니다.");

    private final HttpStatus status;
    private final String message;
}
