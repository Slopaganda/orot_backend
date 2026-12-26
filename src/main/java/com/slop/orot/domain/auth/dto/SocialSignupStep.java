package com.slop.orot.domain.auth.dto;

// 소셜 로그인 뒤에 할 일
public enum SocialSignupStep {
    VERIFY_EMAIL,   // 인증번호로 이메일 확인
    SIGNUP,         // 닉네임을 정하고 가입
    ALREADY_JOINED  // 같은 이메일의 회원이 있어서 원래 쓰던 방법으로 로그인
}
