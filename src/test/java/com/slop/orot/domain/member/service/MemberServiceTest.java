package com.slop.orot.domain.member.service;

import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.auth.service.EmailVerificationService;
import com.slop.orot.domain.member.dto.PasswordChangeRequest;
import com.slop.orot.domain.member.dto.WithdrawRequest;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.global.jwt.JwtProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final Long MEMBER_ID = 15L;
    private static final String EMAIL = "a@gmail.com";

    @Mock private MemberRepository memberRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private JwtProvider jwtProvider;
    @Mock private EmailVerificationService emailVerificationService;

    @InjectMocks private MemberService memberService;

    @BeforeEach
    void startTransaction() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void endTransaction() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("비밀번호가 있는 회원은 인증번호를 보내도 비밀번호 없이 탈퇴할 수 없다")
    void withdraw_passwordRequired() {
        Member member = givenMember("hash");

        assertErrorCode(() -> memberService.withdraw(MEMBER_ID, new WithdrawRequest(null, "123456", null)),
                ErrorCode.PASSWORD_MISMATCH);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("비밀번호가 없는 회원은 인증번호를 확인하고 탈퇴한다")
    void withdraw_withCode() {
        Member member = givenMember(null);

        memberService.withdraw(MEMBER_ID, new WithdrawRequest(null, "123456", null));

        verify(emailVerificationService).confirmCode(EMAIL, "123456");
        assertThat(member.getStatus()).isEqualTo(MemberStatus.INACTIVE);
    }

    @Test
    @DisplayName("비밀번호가 없는 회원이 인증번호를 보내지 않거나 틀리면 탈퇴할 수 없다")
    void withdraw_codeFailed() {
        Member member = givenMember(null);
        willThrow(new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH))
                .given(emailVerificationService).confirmCode(EMAIL, "000000");

        assertErrorCode(() -> memberService.withdraw(MEMBER_ID, new WithdrawRequest("any", null, null)),
                ErrorCode.EMAIL_NOT_VERIFIED);
        assertErrorCode(() -> memberService.withdraw(MEMBER_ID, new WithdrawRequest(null, "000000", null)),
                ErrorCode.EMAIL_CODE_MISMATCH);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    @DisplayName("비밀번호가 없는 회원이 비밀번호를 바꾸려 하면 먼저 만들라고 알려 준다")
    void changePassword_notSet() {
        given(memberRepository.findByIdForUpdate(MEMBER_ID)).willReturn(Optional.of(member(null)));

        assertErrorCode(() -> memberService.changePassword(MEMBER_ID,
                new PasswordChangeRequest("Old1234!", "New1234!")), ErrorCode.PASSWORD_NOT_SET);
    }

    private Member givenMember(String password) {
        Member member = member(password);
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member));
        return member;
    }

    private static Member member(String password) {
        return Member.builder().email(EMAIL).password(password).role(Role.USER).build();
    }

    private static void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
