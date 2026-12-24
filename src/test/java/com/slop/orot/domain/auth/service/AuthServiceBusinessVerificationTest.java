package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.BusinessVerificationRequest;
import com.slop.orot.domain.auth.dto.CompanySignupRequest;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.global.jwt.JwtProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceBusinessVerificationTest {
    @Mock MemberRepository members;
    @Mock UserRepository users;
    @Mock CompanyRepository companies;
    @Mock PasswordEncoder encoder;
    @Mock JwtProvider jwtProvider;
    @Mock RefreshTokenRepository refreshTokens;
    @Mock EmailVerificationRepository emails;
    @Mock BusinessVerificationService businesses;
    @InjectMocks AuthService auth;

    @Test
    void directSignupMustPassBusinessVerificationBeforeSaving() {
        var date = LocalDate.of(2020, 1, 1);
        var request = new CompanySignupRequest("test@example.com", "Test1234!", "테스트기업",
                "1234567891", null, null, "token", "대표자", date);
        var verification = new BusinessVerificationRequest(request.email(), request.emailToken(),
                request.companyName(), request.businessNumber(), request.representativeName(), date);
        given(emails.isVerified(request.email(), request.emailToken())).willReturn(true);
        willThrow(new BusinessException(ErrorCode.BUSINESS_INFORMATION_MISMATCH)).given(businesses).verify(verification);

        assertThatThrownBy(() -> auth.signupCompany(request))
                .extracting("errorCode").isEqualTo(ErrorCode.BUSINESS_INFORMATION_MISMATCH);
        verify(businesses).verify(verification);
        verify(members, never()).saveAndFlush(any());
        verifyNoInteractions(companies, encoder);
    }
}
