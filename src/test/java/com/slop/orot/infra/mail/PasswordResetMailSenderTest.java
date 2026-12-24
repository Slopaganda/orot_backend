package com.slop.orot.infra.mail;

import com.slop.orot.domain.member.entity.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PasswordResetMailSenderTest {
    @Mock JavaMailSender mailSender;

    @ParameterizedTest
    @CsvSource({
            "USER,http://localhost:5173/reset-password,http://localhost:5173/reset-password?token=test-token",
            "COMPANY,http://localhost:5173/reset-password,http://localhost:5173/corp/reset-password?token=test-token",
            "USER,https://www.blindorot.xyz/reset-password,https://www.blindorot.xyz/reset-password?token=test-token",
            "COMPANY,https://www.blindorot.xyz/reset-password,https://www.blindorot.xyz/corp/reset-password?token=test-token"
    })
    void choosesMemberLinkOnConfiguredOrigin(Role role, String baseUrl, String expectedLink) {
        var sender = new PasswordResetMailSender(mailSender, "noreply@orot.invalid", baseUrl, 15);
        sender.send("account@example.invalid", "test-token", role);

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly("account@example.invalid");
        assertThat(message.getValue().getText()).contains(expectedLink, "15분");
    }

    @Test
    void companyLinkDoesNotInheritUnrelatedQueryOrFragment() {
        var sender = new PasswordResetMailSender(mailSender, "noreply@orot.invalid",
                "https://www.blindorot.xyz/reset-password?source=legacy#form", 15);
        sender.send("company@example.invalid", "test-token", Role.COMPANY);

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getText()).contains("https://www.blindorot.xyz/corp/reset-password?token=test-token")
                .doesNotContain("source=legacy", "#form");
    }
}
