package com.slop.orot.infra.mail;

import com.slop.orot.domain.member.entity.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class PasswordResetMailSender {

    private final JavaMailSender mailSender;
    private final String from;
    private final String linkBaseUrl;
    private final String companyLinkBaseUrl;
    private final long tokenTtlMinutes;

    public PasswordResetMailSender(JavaMailSender mailSender,
                                   @Value("${spring.mail.username}") String from,
                                   @Value("${password-reset.link-base-url}") String linkBaseUrl,
                                   @Value("${password-reset.token-ttl-minutes}") long tokenTtlMinutes) {
        this.mailSender = mailSender;
        this.from = from;
        this.linkBaseUrl = linkBaseUrl;
        // 개인 링크와 같은 출처를 사용하므로 기존 로컬·배포 URL 설정을 그대로 쓸 수 있다.
        this.companyLinkBaseUrl = UriComponentsBuilder.fromUriString(linkBaseUrl)
                .replacePath("/corp/reset-password")
                .replaceQuery(null)
                .fragment(null)
                .build().toUriString();
        this.tokenTtlMinutes = tokenTtlMinutes;
    }

    /**
     * 비밀번호 재설정 링크 메일 전송
     *
     * @param to    받는 사람 이메일
     * @param token 링크에 담을 재설정 토큰
     * @param role  DB에서 조회한 실제 회원 유형
     * @throws org.springframework.mail.MailException 메일 발송에 실패했을 때
     * */
    public void send(String to, String token, Role role) {
        String link = UriComponentsBuilder.fromUriString(role == Role.COMPANY ? companyLinkBaseUrl : linkBaseUrl)
                .queryParam("token", token)
                .build()
                .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(from);
        message.setTo(to);
        message.setSubject("[OROT] 비밀번호 재설정 안내");
        message.setText("""
                아래 링크에서 새 비밀번호를 설정해 주세요.
                %s

                링크는 %d분 동안만 쓸 수 있고, 한 번 쓰면 다시 쓸 수 없습니다.

                직접 요청하지 않았다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않습니다.
                """.formatted(link, tokenTtlMinutes));

        mailSender.send(message);
    }
}
