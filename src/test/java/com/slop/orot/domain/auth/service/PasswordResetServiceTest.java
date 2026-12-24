package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.PasswordResetRequest;
import com.slop.orot.domain.auth.repository.PasswordResetRepository;
import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.mail.PasswordResetMailSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
    private static final String EMAIL = "account@example.invalid";
    @Mock MemberRepository members;
    @Mock PasswordResetRepository resets;
    @Mock RefreshTokenRepository refreshTokens;
    @Mock PasswordResetMailSender mail;
    @Mock PasswordEncoder encoder;
    @InjectMocks PasswordResetService service;

    private Member member(Role role) {
        var member = Member.builder().email(EMAIL).password("unused-test-password").role(role).build();
        ReflectionTestUtils.setField(member, "memberId", 42L);
        return member;
    }

    private void allow(Member member) {
        given(resets.reserveSend(EMAIL)).willReturn(true);
        given(members.findByEmail(EMAIL)).willReturn(Optional.of(member));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"USER", "COMPANY"})
    void passesStoredMemberRoleToMailSender(Role role) {
        allow(member(role));
        service.requestReset(new PasswordResetRequest(EMAIL));

        var token = ArgumentCaptor.forClass(String.class);
        verify(resets).saveToken(eq(42L), token.capture());
        verify(mail).send(EMAIL, token.getValue(), role);
    }

    @Test
    void unknownEmailDoesNotSendMailOrDiscloseAccount() {
        given(resets.reserveSend(EMAIL)).willReturn(true);
        given(members.findByEmail(EMAIL)).willReturn(Optional.empty());
        assertThatCode(() -> service.requestReset(new PasswordResetRequest(EMAIL))).doesNotThrowAnyException();
        verify(resets, never()).saveToken(anyLong(), anyString());
        verifyNoInteractions(mail);
    }

    @ParameterizedTest
    @EnumSource(value = MemberStatus.class, names = {"INACTIVE", "SUSPENDED"})
    void inactiveMemberDoesNotReceiveLink(MemberStatus status) {
        var member = member(Role.COMPANY);
        if (status == MemberStatus.INACTIVE) member.withdraw();
        else member.suspend();
        allow(member);

        assertThatCode(() -> service.requestReset(new PasswordResetRequest(EMAIL))).doesNotThrowAnyException();
        verify(resets, never()).saveToken(anyLong(), anyString());
        verifyNoInteractions(mail);
    }

    @Test
    void rateLimitIsCheckedBeforeAccountLookup() {
        assertThatThrownBy(() -> service.requestReset(new PasswordResetRequest(EMAIL)))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_SEND_LIMITED);
        verifyNoInteractions(members, mail);
    }

    @Test
    void failedMailRemovesJustCreatedTokenAndKeepsNeutralResponse() {
        allow(member(Role.COMPANY));
        willThrow(new MailSendException("test SMTP failure")).given(mail).send(eq(EMAIL), anyString(), eq(Role.COMPANY));
        assertThatCode(() -> service.requestReset(new PasswordResetRequest(EMAIL))).doesNotThrowAnyException();

        var token = ArgumentCaptor.forClass(String.class);
        verify(resets).saveToken(eq(42L), token.capture());
        verify(resets).deleteToken(42L, token.getValue());
    }

    @Test
    void redisFailureKeepsNeutralResponseAndDoesNotSendMail() {
        allow(member(Role.USER));
        willThrow(new DataAccessResourceFailureException("test Redis failure")).given(resets).saveToken(eq(42L), anyString());
        assertThatCode(() -> service.requestReset(new PasswordResetRequest(EMAIL))).doesNotThrowAnyException();
        verifyNoInteractions(mail);
    }
}
