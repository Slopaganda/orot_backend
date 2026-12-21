package com.slop.orot.domain.member.service;

import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.member.dto.PasswordChangeRequest;
import com.slop.orot.domain.member.dto.WithdrawRequest;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.global.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;

    /**
     * 회원 탈퇴를 처리한다.
     * 비밀번호를 다시 확인한 뒤 계정 상태를 INACTIVE로 바꾸고 Refresh Token을 지운다.
     * 작성한 풀이와 평가 기록은 지우지 않는다.
     *
     * @param memberId 탈퇴하는 회원 ID (Access Token에서 꺼냄)
     * @param request  현재 비밀번호와 탈퇴 사유
     * @throws BusinessException MEMBER_NOT_FOUND: 회원이 없을 때,
     *                           ACCESS_DENIED: 관리자 계정일 때,
     *                           INACTIVE_MEMBER: 이미 탈퇴했거나 비활성화된 계정일 때,
     *                           PASSWORD_MISMATCH: 비밀번호가 다를 때
     */
    @Transactional
    public void withdraw(Long memberId, WithdrawRequest request) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));

        // 관리자 계정은 이 경로로 탈퇴할 수 없다.
        if (member.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }
        if (!passwordEncoder.matches(request.password(), member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        member.withdraw();

        // DB 변경이 확정된 뒤에 지운다. 삭제에 실패해도 재발급 상태 검사로 막힌다
        deleteRefreshTokenAfterCommit(memberId);
    }

    /**
     * 로그인 상태에서 비밀번호를 바꾼다.
     * 현재 비밀번호를 확인한 뒤 새 비밀번호로 바꾸고, Refresh Token을 새로 발급해 교체한다.
     * 이전 Refresh Token은 더 이상 쓸 수 없고, 현재 기기는 로그인 상태를 유지한다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  현재 비밀번호와 새 비밀번호
     * @return 새로 발급한 Refresh Token (컨트롤러가 쿠키로 내려준다)
     * @throws BusinessException MEMBER_NOT_FOUND: 회원이 없을 때,
     *                           INACTIVE_MEMBER: 탈퇴했거나 비활성화된 계정일 때,
     *                           PASSWORD_MISMATCH: 현재 비밀번호가 다를 때,
     *                           PASSWORD_UNCHANGED: 새 비밀번호가 현재와 같을 때
     */
    @Transactional
    public String changePassword(Long memberId, PasswordChangeRequest request) {
        // 같은 계정의 동시 변경 요청이 오래된 비밀번호 검증을 함께 통과하지 못하도록 행을 잠그고 읽는다.
        Member member = memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));

        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        if (!passwordEncoder.matches(request.currentPassword(), member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        if (passwordEncoder.matches(request.newPassword(), member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_UNCHANGED);
        }

        member.changePassword(passwordEncoder.encode(request.newPassword()));

        // Redis 저장이 실패하면 예외로 이 트랜잭션도 취소되어 비밀번호가 바뀌지 않는다
        String newRefreshToken = jwtProvider.createRefreshToken(memberId);
        refreshTokenRepository.save(memberId, newRefreshToken);

        return newRefreshToken;
    }

    private void deleteRefreshTokenAfterCommit(Long memberId) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            refreshTokenRepository.delete(memberId);
                        } catch (RuntimeException e) {
                            log.warn("Refresh Token 삭제 실패: memberId={}, {}",
                                    memberId, e.getClass().getSimpleName());
                        }
                    }
                }
        );
    }
}
