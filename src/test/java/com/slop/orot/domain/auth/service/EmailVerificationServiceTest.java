package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository.VerifyResult;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.mail.VerificationMailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final String EMAIL = "test@orot.dev";

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private EmailVerificationRepository emailVerificationRepository;

    @Mock
    private VerificationMailSender verificationMailSender;

    @InjectMocks
    private EmailVerificationService emailVerificationService;

    @Test
    @DisplayName("저장한 6자리 번호를 메일로 보낸다")
    void sendCode_sendsSavedCode() {
        given(emailVerificationRepository.reserveSend(eq(EMAIL), anyString())).willReturn(true);

        long expiresInSeconds = emailVerificationService.sendCode(EMAIL).expiresInSeconds();

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailVerificationRepository).saveCode(eq(EMAIL), code.capture(), anyString());
        verify(verificationMailSender).send(EMAIL, code.getValue());
        assertThat(code.getValue()).matches("[0-9]{6}");
        assertThat(expiresInSeconds).isEqualTo(300);
    }

    @Test
    @DisplayName("이미 가입한 이메일이면 메일을 보내지 않는다")
    void sendCode_duplicateEmail() {
        given(memberRepository.existsByEmail(EMAIL)).willReturn(true);

        assertErrorCode(() -> emailVerificationService.sendCode(EMAIL), ErrorCode.DUPLICATE_EMAIL);
        verify(verificationMailSender, never()).send(any(), any());
    }

    @Test
    @DisplayName("너무 자주 요청하면 메일을 보내지 않는다")
    void sendCode_limited() {
        given(emailVerificationRepository.reserveSend(eq(EMAIL), anyString())).willReturn(false);

        assertErrorCode(() -> emailVerificationService.sendCode(EMAIL), ErrorCode.EMAIL_SEND_LIMITED);
        verify(verificationMailSender, never()).send(any(), any());
    }

    @Test
    @DisplayName("메일 발송에 실패하면 바로 다시 요청할 수 있게 되돌린다")
    void sendCode_mailFailed() {
        given(emailVerificationRepository.reserveSend(eq(EMAIL), anyString())).willReturn(true);
        willThrow(new MailSendException("실패")).given(verificationMailSender).send(anyString(), anyString());

        assertErrorCode(() -> emailVerificationService.sendCode(EMAIL), ErrorCode.EMAIL_SEND_FAILED);
        verify(emailVerificationRepository).cancelSend(eq(EMAIL), anyString());
    }

    @Test
    @DisplayName("인증번호가 맞으면 저장한 토큰을 돌려준다")
    void verifyCode_success() {
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        given(emailVerificationRepository.verifyCode(eq(EMAIL), eq("123456"), token.capture()))
                .willReturn(VerifyResult.SUCCESS);

        String emailToken = emailVerificationService.verifyCode(EMAIL, "123456").emailToken();

        assertThat(emailToken).isEqualTo(token.getValue());
    }

    @ParameterizedTest
    @CsvSource({
            "EXPIRED, EMAIL_CODE_EXPIRED",
            "MISMATCH, EMAIL_CODE_MISMATCH",
            "ATTEMPTS_EXCEEDED, EMAIL_CODE_ATTEMPTS_EXCEEDED"
    })
    @DisplayName("인증번호 확인에 실패하면 이유에 맞는 에러를 던진다")
    void verifyCode_failed(VerifyResult result, ErrorCode errorCode) {
        given(emailVerificationRepository.verifyCode(eq(EMAIL), eq("123456"), anyString())).willReturn(result);

        assertErrorCode(() -> emailVerificationService.verifyCode(EMAIL, "123456"), errorCode);
    }

    private static void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}