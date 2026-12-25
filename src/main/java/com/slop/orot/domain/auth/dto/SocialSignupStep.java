package com.slop.orot.domain.auth.dto;

// 소셜 로그인 뒤에 할 일
public enum SocialSignupStep {
    VERIFY_EMAIL,   // 인증번호로 이메일 확인
    SIGNUP,         // 닉네임을 정하고 가입
    LINK            // 같은 이메일의 기존 회원에 연결
}
