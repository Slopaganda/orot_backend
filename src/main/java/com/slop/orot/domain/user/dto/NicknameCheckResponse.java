package com.slop.orot.domain.user.dto;

/**
 * 닉네임 중복 검사 결과.
 *
 * @param available 다른 참여자가 쓰지 않는 닉네임이면 true (지금 내 닉네임도 true)
 * */
public record NicknameCheckResponse(boolean available) { }
