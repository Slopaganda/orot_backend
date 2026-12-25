package com.slop.orot.infra.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class VerificationMailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public VerificationMailSender(JavaMailSender mailSender, @Value("${spring.mail.username}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    /**
     * 인증번호 메일 전송 (회원가입, 소셜 계정 연결, 탈퇴)
     *
     * @param to 받는 사람 이메일
     * @param code 6자리 인증번호
     * @throws org.springframework.mail.MailException 메일 발송에 실패했을 때
     * */
    public void send(String to, String code) {
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(from);
        message.setTo(to);
        message.setSubject("[OROT] 이메일 인증번호");
        message.setText("""
                OROT 인증번호는 %s 입니다.
                5분 안에 입력해 주세요.
                
                직접 요청하지 않았다면 이 메일을 무시해 주세요.
                """.formatted(code));

        mailSender.send(message);
    }

}
