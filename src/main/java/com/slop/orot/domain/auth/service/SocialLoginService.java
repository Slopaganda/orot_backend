package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.EmailCodeResponse;
import com.slop.orot.domain.auth.dto.JoinedAccountResponse;
import com.slop.orot.domain.auth.dto.PendingSocialSignup;
import com.slop.orot.domain.auth.dto.SocialLoginResult;
import com.slop.orot.domain.auth.dto.SocialProfile;
import com.slop.orot.domain.auth.dto.SocialSignupResponse;
import com.slop.orot.domain.auth.dto.SocialSignupStep;
import com.slop.orot.domain.auth.dto.TokenResult;
import com.slop.orot.domain.auth.repository.SocialSignupRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.entity.SocialAccount;
import com.slop.orot.domain.member.entity.SocialProvider;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.member.repository.SocialAccountRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// [AUTH-008] 소셜 로그인. 개인 회원만 쓸 수 있고, 이미 가입한 이메일이면 새로 가입하지 않는다
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialLoginService {

    private final SocialAccountRepository socialAccountRepository;
    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final SocialSignupRepository socialSignupRepository;
    private final EmailVerificationService emailVerificationService;
    private final AuthService authService;

    /**
     * 소셜 계정이 회원과 연결돼 있으면 로그인시키고, 아니면 가입을 이어 갈 토큰을 만든다.
     *
     * @param profile 소셜 서비스가 알려 준 사용자 정보
     * @return 로그인 토큰 또는 가입용 토큰
     * @throws BusinessException INACTIVE_MEMBER: 탈퇴했거나 비활성화된 계정일 때
     */
    @Transactional(readOnly = true)
    public SocialLoginResult login(SocialProfile profile) {
        Optional<SocialAccount> account = socialAccountRepository
                .findByProviderAndProviderUserId(profile.provider(), profile.providerUserId());

        if (account.isPresent()) {
            Member member = account.get().getMember();
            validateActive(member);
            return SocialLoginResult.loggedIn(authService.issueTokens(member));
        }

        // 탈퇴한 계정의 이메일이면 안내할 로그인 방법이 없어서 여기서 끝낸다
        if (profile.emailTrusted()) {
            memberRepository.findByEmailIgnoringCase(profile.email()).ifPresent(this::validateActive);
        }

        String signupToken = UUID.randomUUID().toString();
        socialSignupRepository.save(signupToken, PendingSocialSignup.from(profile));

        return SocialLoginResult.signupRequired(signupToken);
    }

    /**
     * 가입을 마치려면 다음에 무엇을 해야 하는지 알려 준다. 같은 이메일의 회원이 있으면 그 로그인 방법을 알려 준다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @return 소셜 서비스, 이메일, 다음 단계, 이미 가입한 회원의 로그인 방법
     */
    @Transactional(readOnly = true)
    public SocialSignupResponse getPending(String signupToken) {
        return toResponse(findPending(signupToken));
    }

    /**
     * 가입할 이메일로 인증번호를 보낸다. 이미 가입한 이메일인지는 인증한 뒤에 알려 주므로 똑같이 보낸다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param email       인증번호를 받을 이메일
     * @return 인증번호 유효 시간(초)
     * @throws BusinessException SOCIAL_EMAIL_MISMATCH: 소셜 서비스에서 받은 이메일과 다를 때
     */
    public EmailCodeResponse sendEmailCode(String signupToken, String email) {
        PendingSocialSignup pending = findPending(signupToken);

        return emailVerificationService.sendCodeToAnyone(resolveEmail(pending, email));
    }

    /**
     * 인증번호를 확인하고 다음 단계를 알려 준다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param email       인증번호를 받은 이메일
     * @param code        사용자가 입력한 인증번호
     * @return 같은 이메일의 회원이 있으면 ALREADY_JOINED와 로그인 방법, 없으면 SIGNUP
     * @throws BusinessException 인증번호가 틀렸을 때,
     *                           SOCIAL_EMAIL_MISMATCH: 소셜 서비스에서 받은 이메일과 다를 때,
     *                           INACTIVE_MEMBER: 탈퇴했거나 비활성화된 계정의 이메일일 때
     */
    @Transactional(readOnly = true)
    public SocialSignupResponse verifyEmail(String signupToken, String email, String code) {
        PendingSocialSignup pending = findPending(signupToken);
        String signupEmail = resolveEmail(pending, email);
        emailVerificationService.confirmCode(signupEmail, code);

        // 탈퇴한 계정의 이메일이면 저장하지 않아서, 직접 입력한 사람은 다른 이메일로 다시 인증할 수 있다
        memberRepository.findByEmailIgnoringCase(signupEmail).ifPresent(this::validateActive);

        PendingSocialSignup verified = pending.verified(signupEmail);
        socialSignupRepository.save(signupToken, verified);

        return toResponse(verified);
    }

    /**
     * 처음 온 사람을 비밀번호 없는 개인 회원으로 가입시키고 로그인한다.
     *
     * @param signupToken 쿠키에 담긴 가입용 토큰
     * @param nickname    사용할 닉네임
     * @return 발급한 토큰
     * @throws BusinessException EMAIL_NOT_VERIFIED: 이메일을 확인하지 않았을 때,
     *                           DUPLICATE_EMAIL: 그사이 같은 이메일로 가입했을 때,
     *                           DUPLICATE_NICKNAME: 이미 쓰는 닉네임일 때,
     *                           SOCIAL_ALREADY_LINKED: 그사이 같은 소셜 계정으로 가입했을 때
     */
    @Transactional
    public TokenResult signup(String signupToken, String nickname) {
        PendingSocialSignup pending = findPending(signupToken);

        if (!pending.hasConfirmedEmail()) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        if (memberRepository.findByEmailIgnoringCase(pending.email()).isPresent()) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (userRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        Member member = Member.builder()
                .email(pending.email())
                .role(Role.USER)
                .build();
        saveOrThrow(memberRepository, member, ErrorCode.DUPLICATE_EMAIL);

        User user = User.builder()
                .member(member)
                .nickname(nickname)
                .build();
        saveOrThrow(userRepository, user, ErrorCode.DUPLICATE_NICKNAME);

        SocialAccount account = SocialAccount.builder()
                .member(member)
                .provider(pending.provider())
                .providerUserId(pending.providerUserId())
                .build();
        saveOrThrow(socialAccountRepository, account, ErrorCode.SOCIAL_ALREADY_LINKED);
        deletePendingAfterCommit(signupToken);

        return authService.issueTokens(member);
    }

    private PendingSocialSignup findPending(String signupToken) {
        return Optional.ofNullable(signupToken)
                .flatMap(socialSignupRepository::find)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOCIAL_SIGNUP_EXPIRED));
    }

    // 소셜 서비스에서 받은 이메일이 있으면 그 이메일만 쓴다. 다른 이메일을 넣어 남의 가입 정보를 볼 수 없게 한다
    private String resolveEmail(PendingSocialSignup pending, String email) {
        if (pending.email() == null) {
            return email;
        }
        if (!pending.email().equalsIgnoreCase(email)) {
            throw new BusinessException(ErrorCode.SOCIAL_EMAIL_MISMATCH);
        }
        return pending.email();
    }

    // 가입 여부는 이메일 주인에게만 알려 준다. 확인되지 않은 이메일이면 인증번호부터 받는다
    private SocialSignupResponse toResponse(PendingSocialSignup pending) {
        if (!pending.hasConfirmedEmail()) {
            return new SocialSignupResponse(pending.provider(), pending.email(), SocialSignupStep.VERIFY_EMAIL, null);
        }

        return memberRepository.findByEmailIgnoringCase(pending.email())
                .map(member -> new SocialSignupResponse(pending.provider(), pending.email(),
                        SocialSignupStep.ALREADY_JOINED, toJoinedAccount(member)))
                .orElseGet(() -> new SocialSignupResponse(pending.provider(), pending.email(),
                        SocialSignupStep.SIGNUP, null));
    }

    private JoinedAccountResponse toJoinedAccount(Member member) {
        List<SocialProvider> providers = socialAccountRepository
                .findByMember_MemberIdOrderBySocialAccountId(member.getMemberId()).stream()
                .map(SocialAccount::getProvider)
                .toList();

        return new JoinedAccountResponse(member.getRole(), member.hasPassword(), providers);
    }

    private void validateActive(Member member) {
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }
    }

    // DB 저장이 확정된 뒤에 지운다. 확정에 실패하면 남은 정보로 다시 시도할 수 있다
    private void deletePendingAfterCommit(String signupToken) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            socialSignupRepository.delete(signupToken);
                        } catch (RuntimeException e) {
                            log.warn("소셜 가입 정보 삭제 실패: {}", e.getClass().getSimpleName());
                        }
                    }
                }
        );
    }

    // 중복 검사를 동시에 통과한 요청은 DB의 유니크 제약이 막는다. 이때 500 대신 409로 응답한다
    private <T> void saveOrThrow(JpaRepository<T, Long> repository, T entity, ErrorCode duplicateErrorCode) {
        try {
            repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(duplicateErrorCode);
        }
    }
}
