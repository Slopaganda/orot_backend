package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.JoinedAccountResponse;
import com.slop.orot.domain.auth.dto.PendingSocialSignup;
import com.slop.orot.domain.auth.dto.SocialLoginResult;
import com.slop.orot.domain.auth.dto.SocialProfile;
import com.slop.orot.domain.auth.dto.SocialSignupResponse;
import com.slop.orot.domain.auth.dto.SocialSignupStep;
import com.slop.orot.domain.auth.dto.TokenResult;
import com.slop.orot.domain.auth.repository.SocialSignupRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.entity.SocialAccount;
import com.slop.orot.domain.member.entity.SocialProvider;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.member.repository.SocialAccountRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SocialLoginServiceTest {

    private static final String TOKEN = "signup-token";
    private static final String EMAIL = "a@gmail.com";
    private static final TokenResult TOKENS = new TokenResult("access", "refresh", Role.USER);

    @Mock private SocialAccountRepository socialAccountRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private UserRepository userRepository;
    @Mock private SocialSignupRepository socialSignupRepository;
    @Mock private EmailVerificationService emailVerificationService;
    @Mock private AuthService authService;

    @InjectMocks private SocialLoginService socialLoginService;

    @BeforeEach
    void startTransaction() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void endTransaction() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("이미 연결된 소셜 계정이면 바로 로그인한다")
    void login_linked() {
        Member member = member(Role.USER);
        given(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "1"))
                .willReturn(Optional.of(SocialAccount.builder().member(member)
                        .provider(SocialProvider.GOOGLE).providerUserId("1").build()));
        given(authService.issueTokens(member)).willReturn(TOKENS);

        SocialLoginResult result = socialLoginService.login(new SocialProfile(SocialProvider.GOOGLE, "1", EMAIL, true));

        assertThat(result.tokens()).isEqualTo(TOKENS);
        verifyNoInteractions(socialSignupRepository);
    }

    @Test
    @DisplayName("연결된 회원이 비활성화된 계정이면 토큰을 주지 않는다")
    void login_suspended() {
        Member member = member(Role.USER);
        member.suspend();
        given(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "1"))
                .willReturn(Optional.of(SocialAccount.builder().member(member)
                        .provider(SocialProvider.GOOGLE).providerUserId("1").build()));

        assertErrorCode(() -> socialLoginService.login(new SocialProfile(SocialProvider.GOOGLE, "1", EMAIL, true)),
                ErrorCode.INACTIVE_MEMBER);
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("같은 이메일의 회원이 있어도 바로 로그인시키지 않고 가입 정보만 저장한다")
    void login_notLinked() {
        SocialLoginResult result = socialLoginService.login(new SocialProfile(SocialProvider.GOOGLE, "1", EMAIL, true));

        assertThat(result.isLoggedIn()).isFalse();
        verify(socialSignupRepository).save(result.signupToken(), pending(true, false));
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("소셜 서비스가 확인한 이메일이 탈퇴한 계정이면 가입을 시작하지 않는다")
    void login_withdrawnEmail() {
        Member member = member(Role.USER);
        member.withdraw();
        given(memberRepository.findByEmailIgnoringCase(EMAIL)).willReturn(Optional.of(member));

        assertErrorCode(() -> socialLoginService.login(new SocialProfile(SocialProvider.GOOGLE, "1", EMAIL, true)),
                ErrorCode.INACTIVE_MEMBER);
        verifyNoInteractions(socialSignupRepository);
    }

    @Test
    @DisplayName("이메일을 확인하기 전에는 가입 여부를 조회하지도 알려 주지도 않는다")
    void getPending_unverified() {
        givenPending(pending(false, false));

        SocialSignupResponse response = socialLoginService.getPending(TOKEN);

        assertThat(response.nextStep()).isEqualTo(SocialSignupStep.VERIFY_EMAIL);
        assertThat(response.joined()).isNull();
        verifyNoInteractions(memberRepository, socialAccountRepository);
    }

    @Test
    @DisplayName("다음 단계는 이메일 확인 여부와 기존 회원 여부로 정한다")
    void getPending_nextStep() {
        assertThat(nextStep(pending(false, false), false)).isEqualTo(SocialSignupStep.VERIFY_EMAIL);
        assertThat(nextStep(pending(true, false), false)).isEqualTo(SocialSignupStep.SIGNUP);
        assertThat(nextStep(pending(true, false), true)).isEqualTo(SocialSignupStep.ALREADY_JOINED);
        assertThat(nextStep(pending(false, true), true)).isEqualTo(SocialSignupStep.ALREADY_JOINED);
        assertThat(nextStep(pending(false, true), false)).isEqualTo(SocialSignupStep.SIGNUP);
    }

    @Test
    @DisplayName("가입 정보가 없거나 만료됐으면 다시 로그인하게 한다")
    void getPending_expired() {
        assertErrorCode(() -> socialLoginService.getPending(null), ErrorCode.SOCIAL_SIGNUP_EXPIRED);
        assertErrorCode(() -> socialLoginService.getPending(TOKEN), ErrorCode.SOCIAL_SIGNUP_EXPIRED);
    }

    @Test
    @DisplayName("소셜 로그인을 하지 않았으면 인증번호를 보내지 않는다")
    void sendEmailCode_withoutPending() {
        assertErrorCode(() -> socialLoginService.sendEmailCode(null, EMAIL), ErrorCode.SOCIAL_SIGNUP_EXPIRED);
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("인증번호가 틀리면 이메일을 확인한 것으로 저장하지 않는다")
    void verifyEmail_wrongCode() {
        givenPending(pending(false, false));
        willThrow(new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH))
                .given(emailVerificationService).confirmCode(EMAIL, "000000");

        assertErrorCode(() -> socialLoginService.verifyEmail(TOKEN, EMAIL, "000000"), ErrorCode.EMAIL_CODE_MISMATCH);
        verify(socialSignupRepository, never()).save(anyString(), any());
    }

    @Test
    @DisplayName("소셜에서 받은 이메일이 있으면 다른 이메일로는 인증번호를 보내지도 확인하지도 않는다")
    void emailCode_otherEmail() {
        givenPending(pending(false, false));

        assertErrorCode(() -> socialLoginService.sendEmailCode(TOKEN, "victim@gmail.com"),
                ErrorCode.SOCIAL_EMAIL_MISMATCH);
        assertErrorCode(() -> socialLoginService.verifyEmail(TOKEN, "victim@gmail.com", "123456"),
                ErrorCode.SOCIAL_EMAIL_MISMATCH);
        verifyNoInteractions(emailVerificationService, memberRepository);
    }

    @Test
    @DisplayName("소셜에서 이메일을 받지 못했으면 직접 입력한 이메일로 인증한다")
    void verifyEmail_typedEmail() {
        PendingSocialSignup pending = new PendingSocialSignup(SocialProvider.KAKAO, "1", null, false, false);
        givenPending(pending);

        assertThat(socialLoginService.verifyEmail(TOKEN, EMAIL, "123456").nextStep())
                .isEqualTo(SocialSignupStep.SIGNUP);
        verify(emailVerificationService).confirmCode(EMAIL, "123456");
        verify(socialSignupRepository).save(TOKEN, pending.verified(EMAIL));
    }

    @Test
    @DisplayName("이미 가입한 이메일이면 연결하지 않고 원래 쓰던 로그인 방법을 알려 준다")
    void verifyEmail_joined() {
        Member member = member(Role.USER);
        givenPending(pending(false, false));
        given(memberRepository.findByEmailIgnoringCase(EMAIL)).willReturn(Optional.of(member));
        given(socialAccountRepository.findByMember_MemberIdOrderBySocialAccountId(15L))
                .willReturn(List.of(SocialAccount.builder().member(member)
                        .provider(SocialProvider.KAKAO).providerUserId("9").build()));

        SocialSignupResponse response = socialLoginService.verifyEmail(TOKEN, EMAIL, "123456");

        assertThat(response.nextStep()).isEqualTo(SocialSignupStep.ALREADY_JOINED);
        assertThat(response.joined())
                .isEqualTo(new JoinedAccountResponse(Role.USER, true, List.of(SocialProvider.KAKAO)));
        verify(socialAccountRepository, never()).saveAndFlush(any());
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("탈퇴했거나 비활성화된 계정의 이메일이면 확인한 것으로 저장하지 않는다")
    void verifyEmail_inactive() {
        Member member = member(Role.USER);
        member.withdraw();
        givenPending(pending(false, false));
        given(memberRepository.findByEmailIgnoringCase(EMAIL)).willReturn(Optional.of(member));

        assertErrorCode(() -> socialLoginService.verifyEmail(TOKEN, EMAIL, "123456"), ErrorCode.INACTIVE_MEMBER);
        verify(socialSignupRepository, never()).save(anyString(), any());
    }

    @Test
    @DisplayName("소셜로 가입하면 비밀번호 없는 개인 회원을 만들고 소셜 계정을 연결한다")
    void signup_success() {
        givenPending(pending(true, false));
        given(authService.issueTokens(any())).willReturn(TOKENS);

        assertThat(socialLoginService.signup(TOKEN, "오롯이")).isEqualTo(TOKENS);

        ArgumentCaptor<Member> member = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(member.capture());
        assertThat(member.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(member.getValue().getRole()).isEqualTo(Role.USER);
        assertThat(member.getValue().hasPassword()).isFalse();
        verify(userRepository).saveAndFlush(any(User.class));

        ArgumentCaptor<SocialAccount> account = ArgumentCaptor.forClass(SocialAccount.class);
        verify(socialAccountRepository).saveAndFlush(account.capture());
        assertThat(account.getValue().getMember()).isSameAs(member.getValue());
        assertThat(account.getValue().getProviderUserId()).isEqualTo("1");
    }

    @Test
    @DisplayName("이메일을 확인하지 않았으면 가입할 수 없다")
    void signup_notVerified() {
        givenPending(pending(false, false));

        assertErrorCode(() -> socialLoginService.signup(TOKEN, "오롯이"), ErrorCode.EMAIL_NOT_VERIFIED);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("같은 이메일의 회원이 있으면 새로 가입할 수 없다")
    void signup_duplicateEmail() {
        givenPending(pending(true, false));
        given(memberRepository.findByEmailIgnoringCase(EMAIL)).willReturn(Optional.of(member(Role.USER)));

        assertErrorCode(() -> socialLoginService.signup(TOKEN, "오롯이"), ErrorCode.DUPLICATE_EMAIL);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    private SocialSignupStep nextStep(PendingSocialSignup pending, boolean hasMember) {
        givenPending(pending);
        lenient().when(memberRepository.findByEmailIgnoringCase(EMAIL))
                .thenReturn(hasMember ? Optional.of(member(Role.USER)) : Optional.empty());

        return socialLoginService.getPending(TOKEN).nextStep();
    }

    private void givenPending(PendingSocialSignup pending) {
        given(socialSignupRepository.find(TOKEN)).willReturn(Optional.of(pending));
    }

    private static PendingSocialSignup pending(boolean emailTrusted, boolean emailVerified) {
        return new PendingSocialSignup(SocialProvider.GOOGLE, "1", EMAIL, emailTrusted, emailVerified);
    }

    private static Member member(Role role) {
        Member member = Member.builder().email(EMAIL).password("hash").role(role).build();
        ReflectionTestUtils.setField(member, "memberId", 15L);
        return member;
    }

    private static void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
