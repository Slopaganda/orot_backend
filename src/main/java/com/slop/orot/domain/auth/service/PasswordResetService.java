package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.PasswordResetConfirmRequest;
import com.slop.orot.domain.auth.dto.PasswordResetRequest;
import com.slop.orot.domain.auth.repository.PasswordResetRepository;
import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.mail.PasswordResetMailSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final MemberRepository memberRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetMailSender passwordResetMailSender;
    private final PasswordEncoder passwordEncoder;

    /**
     * 비밀번호 재설정 링크를 메일로 보낸다.
     * 가입하지 않은 이메일이거나 탈퇴·비활성 계정이어도 같은 응답을 주어 계정 유무가 드러나지 않게 한다.
     * 횟수 제한은 가입 여부를 보기 전에 적용해서, 가입 여부와 상관없이 똑같이 동작한다.
     * 메일 발송에 실패해도 응답은 같고, 서버 로그에만 남긴다.
     *
     * @param request 재설정 링크를 받을 이메일
     * @throws BusinessException EMAIL_SEND_LIMITED: 너무 자주 요청했을 때
     * */
    public void requestReset(PasswordResetRequest request) {
        String email = request.email();

        if (!passwordResetRepository.reserveSend(email)) {
            throw new BusinessException(ErrorCode.EMAIL_SEND_LIMITED);
        }

        Optional<Member> member = memberRepository.findByEmail(email)
                .filter(found -> found.getStatus() == MemberStatus.ACTIVE);

        if (member.isEmpty()) {
            return;
        }

        Long memberId = member.get().getMemberId();
        String token = createToken();

        // 활성 계정에서만 Redis 오류가 서버 오류로 바뀌면 계정 유무가 드러나므로, 모든 실패를 로그만 남기고 같은 응답을 준다.
        // 예외 메시지에 이메일 주소가 들어 있을 수 있어 종류만 남긴다.
        try {
            passwordResetRepository.saveToken(memberId, token);
            passwordResetMailSender.send(member.get().getEmail(), token, member.get().getRole());
        } catch (MailException e) {
            log.error("비밀번호 재설정 메일 발송 실패: {}", e.getClass().getSimpleName());
            deleteTokenQuietly(memberId, token);
        } catch (DataAccessException e) {
            log.error("비밀번호 재설정 토큰 저장 실패: {}", e.getClass().getSimpleName());
        }
    }

    /**
     * 메일 링크로 받은 토큰으로 비밀번호를 새로 설정한다.
     * 비밀번호 확인 값은 토큰을 쓰기 전에 검사해서, 입력을 잘못해도 링크가 쓸모없어지지 않게 한다.
     * 성공하면 Refresh Token을 지워 다른 기기의 로그인도 끊는다.
     *
     * @param request 토큰과 새 비밀번호, 비밀번호 확인
     * @throws BusinessException PASSWORD_CONFIRM_MISMATCH: 비밀번호 확인이 다를 때,
     *                           INVALID_RESET_TOKEN: 토큰이 없거나 만료됐거나 이미 썼거나, 계정이 활성 상태가 아닐 때
     * */
    @Transactional
    public void resetPassword(PasswordResetConfirmRequest request) {
        if (!request.newPassword().equals(request.newPasswordConfirm())) {
            throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        }

        Long memberId = passwordResetRepository.consumeToken(request.token())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_RESET_TOKEN));

        Member member = memberRepository.findById(memberId)
                .filter(found -> found.getStatus() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_RESET_TOKEN));

        member.changePassword(passwordEncoder.encode(request.newPassword()));

        // Redis 삭제가 실패하면 예외로 이 트랜잭션도 취소되어 비밀번호가 바뀌지 않는다.
        refreshTokenRepository.delete(memberId);
    }

    // 메일 발송 실패 뒤 토큰 정리가 다시 실패해도 응답은 바꾸지 않는다. 남은 토큰은 유효 시간이 지나면 사라진다.
    private void deleteTokenQuietly(Long memberId, String token) {
        try {
            passwordResetRepository.deleteToken(memberId, token);
        } catch (DataAccessException e) {
            log.error("비밀번호 재설정 토큰 삭제 실패: {}", e.getClass().getSimpleName());
        }
    }

    private String createToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
