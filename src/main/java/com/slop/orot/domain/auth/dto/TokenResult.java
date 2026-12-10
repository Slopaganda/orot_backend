package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.Role;

public record TokenResult(String accessToken, String refreshToken, Role role) {
}
