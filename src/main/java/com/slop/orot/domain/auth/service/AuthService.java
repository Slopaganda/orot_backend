package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.*;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.global.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final BusinessVerificationService businessVerificationService;

    /**
     * 가입 전에 이미 사용 중인 값인지 확인한다.
     *
     * @param duplicateCheckRequest 확인할 항목과 값
     * @return 사용할 수 있으면 available이 true
     * */
    @Transactional(readOnly = true)
    public DuplicateCheckResponse checkDuplicate(
            DuplicateCheckRequest duplicateCheckRequest) {

        String value = duplicateCheckRequest.value();

        boolean exists = switch (duplicateCheckRequest.type()) {
            case EMAIL -> memberRepository.existsByEmail(value);
            case NICKNAME -> userRepository.existsByNickname(value);
            case BUSINESS_NUMBER ->  companyRepository.existsByBusinessNumber(value);
        };

        return new DuplicateCheckResponse(!exists);
    }

    /**
     * 개인 회원가입을 처리한다.
     * 이메일과 닉네임 중복을 확인한 뒤 Member와 User를 함께 저장한다.
     *
     * @param userSignupRequest 이메일, 비밀번호, 닉네임이 담긴 가입 요청
     * @return 생성된 회원의 memberId
     * @throws BusinessException 이메일 인증을 하지 않았거나, 이메일 또는 닉네임이 이미 사용 중일 때
     *
     */

    @Transactional
    public Long signupUser(UserSignupRequest userSignupRequest) {
        validateEmailVerified(userSignupRequest.email(), userSignupRequest.emailToken());

        if (memberRepository.existsByEmail(userSignupRequest.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        if (userRepository.existsByNickname(userSignupRequest.nickname())) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        Member member = Member.builder()
                .email(userSignupRequest.email())
                .password(passwordEncoder.encode(userSignupRequest.password()))
                .role(Role.USER)
                .build();

        saveOrThrow(memberRepository, member, ErrorCode.DUPLICATE_EMAIL);

        User user = User.builder()
                .member(member)
                .nickname(userSignupRequest.nickname())
                .build();

        saveOrThrow(userRepository, user, ErrorCode.DUPLICATE_NICKNAME);

        deleteTokenAfterCommit(userSignupRequest.email(), userSignupRequest.emailToken());

        return member.getMemberId();
    }

    /**
     * 기업 회원가입을 처리한다.
     * 이메일과 사업자등록번호 중복을 확인한 뒤 Member와 Company를 함께 저장한다.
     * 기업은 가입 직후 PENDING 상태이며, 승인 전까지 문제 게시가 제한된다.
     *
     * @param companySignupRequest 이메일, 비밀번호, 회사 정보가 담긴 가입요청
     * @return 생성된 회원의 memberId
     * @throws BusinessException 이메일 인증을 하지 않았거나, 이메일 또는 사업자 등록번호가 이미 사용 중일 때
     *
     */
    @Transactional
    public Long signupCompany(CompanySignupRequest companySignupRequest) {
        validateEmailVerified(companySignupRequest.email(),  companySignupRequest.emailToken());

        if (memberRepository.existsByEmail(companySignupRequest.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 확인 버튼을 건너뛰거나 확인 후 정보를 바꾼 요청도 다시 검증한다.
        businessVerificationService.verify(new BusinessVerificationRequest(
                companySignupRequest.email(), companySignupRequest.emailToken(),
                companySignupRequest.companyName(), companySignupRequest.businessNumber(),
                companySignupRequest.representativeName(), companySignupRequest.openingDate()));

        Member member = Member.builder()
                .email(companySignupRequest.email())
                .password(passwordEncoder.encode(companySignupRequest.password()))
                .role(Role.COMPANY)
                .build();

        saveOrThrow(memberRepository, member, ErrorCode.DUPLICATE_EMAIL);

        Company company = Company.builder()
                .member(member)
                .companyName(companySignupRequest.companyName())
                .businessNumber(companySignupRequest.businessNumber())
                .industry(companySignupRequest.industry())
                .introduction(companySignupRequest.introduction())
                .build();

        saveOrThrow(companyRepository, company, ErrorCode.DUPLICATE_BUSINESS_NUMBER);
        deleteTokenAfterCommit(companySignupRequest.email(), companySignupRequest.emailToken());

        return member.getMemberId();
    }

    /**
     * 로그인 처리 로직
     * 이메일로 회원을 조회하고 비밀번호와 계정 상태를 차례로 검증
     * 이메일 없음, 비밀번호 불일치 같은 에러로 응답해 가입여부 노출되지 않게 처리
     *
     * @param loginRequest 이메일, 비밀번호가 담긴 로그인 요청
     * @return 발급된 Access Token과 Refresh Token이 담긴 로그인 응답
     * @throws BusinessException 이메일 or 비밀번호가 올바르지 않거나, 비활성화된 계정일 때
     *
     */
    @Transactional(readOnly = true)
    public TokenResult login(LoginRequest loginRequest) {
        Member member = memberRepository.findByEmail(loginRequest.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        // 소셜로만 가입한 회원은 비밀번호가 없다. 가입 방법이 드러나지 않게 같은 에러로 응답한다
        if (!member.hasPassword() || !passwordEncoder.matches(loginRequest.password(), member.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        // 비밀번호 검증 후 상태를 확인해야 이메일 존재 여부가 노출되지 않음.
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        // 로그인 화면의 회원 유형과 다르면 토큰을 발급하지 않음.
        if (member.getRole() != loginRequest.role()) {
            throw new BusinessException(ErrorCode.LOGIN_ROLE_MISMATCH);
        }

        return issueTokens(member);
    }

    /**
     * 본인 확인을 마친 회원에게 토큰을 발급한다. 이메일 로그인과 소셜 로그인이 함께 쓴다.
     *
     * @param member 로그인시킬 회원
     * @return 발급된 Access Token과 Refresh Token, 회원 역할
     */
    TokenResult issueTokens(Member member) {
        String accessToken = jwtProvider.createAccessToken(member.getMemberId(), member.getRole());
        String refreshToken = jwtProvider.createRefreshToken(member.getMemberId());

        refreshTokenRepository.save(member.getMemberId(), refreshToken);

        return new TokenResult(accessToken, refreshToken, member.getRole());
    }

    /**
     * Access Token 재발급 및 검증 로직
     * Refresh Token이 유효하고 Redis에 저장된 값과 같을때만 새 토큰을 발급
     * 새 Refresh Token으로 교체(rotation)해서 이전 토큰은 더 쓸 수 없게 함
     *
     * @param refreshToken 쿠키에서 꺼낸 Refresh Token (쿠키가 없으면 null)
     * @return 새로 발급된 Access Token, Refresh Token과 회원 역할
     * @throws BusinessException 토큰이 유효하지 않거나 저장된 값과 다르거나, 비활성화 된 계정일 때
     *
     */
    @Transactional(readOnly = true)
    public TokenResult reissue(String refreshToken) {

        // 1. Refresh Token이 진짜인지 검증
        if (!jwtProvider.validateToken(refreshToken) || !jwtProvider.isRefreshToken(refreshToken)) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 2. 토큰에서 누구 것인지 꺼내기
        Long memberId = jwtProvider.getMemberId(refreshToken);

        // 3. 서버가 기억하는 토큰 찾기(Redis에서 RT:{memberId} key 값을 꺼낸다)
        String savedToken = refreshTokenRepository.findByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        // 4. 꺼내온 토큰 검증
        if (!savedToken.equals(refreshToken)) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 5. 회원 토큰이 지금도 유효한지 확인하기
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        // 6. 새 토큰 발급 및 교체
        String newAccessToken = jwtProvider.createAccessToken(memberId, member.getRole());
        String newRefreshToken = jwtProvider.createRefreshToken(memberId);

        if (!refreshTokenRepository.rotate(memberId, refreshToken, newRefreshToken)) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return new TokenResult(newAccessToken, newRefreshToken, member.getRole());
    }

    /**
     * 로그아웃 처리
     * Redis에 저장된 Refresh Token을 삭제해 더 이상 재발급 할 수 없게 한다.
     *
     * @param memberId 로그아웃 하는 회원 ID
     * */
    public void logout(Long memberId) {
        refreshTokenRepository.delete(memberId);
    }

    private void validateEmailVerified(String email, String emailToken) {
        if (!emailVerificationRepository.isVerified(email,  emailToken)) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
    }

    // DB 저장이 확정(commit)된 뒤에 토큰을 지운다. 확정에 실패하면 토큰이 남아 다시 가입할 수 있다.
    private void deleteTokenAfterCommit(String email, String emailToken) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            emailVerificationRepository.deleteToken(email, emailToken);
                        } catch (RuntimeException e) {
                            // 가입은 이미 끝났으므로 실패로 응답하지 않는다. 남은 토큰은 30분 뒤 사라진다.
                            log.warn("이메일 인증 토큰 삭제 실패: {}", e.getClass().getSimpleName());
                        }
                    }
                }
        );
    }

    // 중복 검사를 동시에 통과한 요청은 DB의 유니크 제약이 막음. 이때 500 대신 409로 응답
    private <T> void saveOrThrow(JpaRepository<T, Long> repository, T entity, ErrorCode duplicateErrorCode) {
        try {
            repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(duplicateErrorCode);
        }
    }
}
