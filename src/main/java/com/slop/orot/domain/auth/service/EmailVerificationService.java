package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.EmailCodeResponse;
import com.slop.orot.domain.auth.dto.EmailVerifyResponse;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.mail.VerificationMailSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final VerificationMailSender verificationMailSender;

    /**
     * 가입할 이메일로 6자리 인증번호를 보낸다.
     *
     * @param email 인증번호 받을 이메일
     * @return 인증번호 유효 시간(초)
     * @throws BusinessException 이미 가입한 이메일이거나, 너무 자주 요청 했거나, 메일 발송에 실패했을 때
     * */
    public EmailCodeResponse sendCode(String email) {
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        return sendCodeToAnyone(email);
    }

    /**
     * 가입 여부와 상관없이 인증번호를 보낸다. 이미 가입한 회원의 본인 확인에도 쓴다.
     *
     * @param email 인증번호 받을 이메일
     * @return 인증번호 유효 시간(초)
     * @throws BusinessException 너무 자주 요청 했거나, 메일 발송에 실패했을 때
     * */
    public EmailCodeResponse sendCodeToAnyone(String email) {
        String sendId = UUID.randomUUID().toString();

        if (!emailVerificationRepository.reserveSend(email, sendId)) {
            throw new BusinessException(ErrorCode.EMAIL_SEND_LIMITED);
        }

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        emailVerificationRepository.saveCode(email, code, sendId);

        try {
            verificationMailSender.send(email, code);
        } catch (MailException e) {
            // 예외 메세지에 이메일 주소가 들어 있을 수 있어 종류만 남긴다.
            log.error("인증 메일 발송 실패: {}", e.getClass().getSimpleName());
            emailVerificationRepository.cancelSend(email, sendId);
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED);
        }

        return new EmailCodeResponse(EmailVerificationRepository.CODE_TTL.toSeconds());
    }

    /**
     * 인증번호를 확인하고, 맞으면 가입할 때 쓸 인증 토큰을 돌려준다.
     *
     * @param email 인증할 이메일
     * @param code 사용자가 입력한 인증번호
     * @return 이메일 인증 토큰
     * @throws BusinessException 인증번호가 틀렸거나 만료됐을 때
     * */
    public EmailVerifyResponse verifyCode(String email, String code) {
        String token = UUID.randomUUID().toString();
        EmailVerificationRepository.VerifyResult result = emailVerificationRepository.verifyCode(email, code, token);

        return switch (result) {
            case SUCCESS -> new EmailVerifyResponse(token);
            case EXPIRED -> throw new BusinessException(ErrorCode.EMAIL_CODE_EXPIRED);
            case MISMATCH -> throw new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH);
            case ATTEMPTS_EXCEEDED -> throw new BusinessException(ErrorCode.EMAIL_CODE_ATTEMPTS_EXCEEDED);
        };
    }

    /**
     * 인증번호가 맞는지만 확인한다. 이메일 가입에 쓰는 토큰은 필요 없어서 바로 지운다.
     *
     * @param email 인증할 이메일
     * @param code 사용자가 입력한 인증번호
     * @throws BusinessException 인증번호가 틀렸거나 만료됐을 때
     * */
    public void confirmCode(String email, String code) {
        emailVerificationRepository.deleteToken(email, verifyCode(email, code).emailToken());
    }
}
