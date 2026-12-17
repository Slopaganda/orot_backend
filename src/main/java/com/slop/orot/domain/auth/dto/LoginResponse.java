package com.slop.orot.domain.auth.dto;

import com.slop.orot.domain.member.entity.Role;

public record LoginResponse(String accessToken, Role role) { }
