package com.slop.orot.domain.answerreview.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContactRequestTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 14, 0);
    private static final String EMAIL = "user@example.com";

    private static ContactRequest request(String providedEmail) {
        return ContactRequest.builder().providedEmail(providedEmail).now(NOW).build();
    }

    @Test
    @DisplayName("동의해서 이메일을 받으면 PROVIDED이고 더 요청할 수 없다")
    void provided() {
        ContactRequest request = request(EMAIL);

        assertThat(request.getStatus()).isEqualTo(ContactRequestStatus.PROVIDED);
        assertThat(request.getProvidedEmail()).isEqualTo(EMAIL);
        assertThat(request.isFinished()).isTrue();
        assertThat(request.canRequestAgainAt()).isNull();
    }

    @Test
    @DisplayName("거절되면 마지막 요청 7일 뒤부터 다시 요청할 수 있다")
    void deniedCanRequestAgainAfterSevenDays() {
        ContactRequest request = request(null);
        LocalDateTime at = NOW.plusDays(7);

        assertThat(request.getStatus()).isEqualTo(ContactRequestStatus.DENIED);
        assertThat(request.isFinished()).isFalse();
        assertThat(request.canRequestAgainAt()).isEqualTo(at);
        assertThat(request.canRequestAgain(at.minusSeconds(1))).isFalse();
        assertThat(request.canRequestAgain(at)).isTrue();
    }

    @Test
    @DisplayName("7일이 지나기 전에 다시 요청하면 예외가 나고 값은 바뀌지 않는다")
    void requestAgainTooEarly() {
        ContactRequest request = request(null);

        assertThatThrownBy(() -> request.requestAgain(EMAIL, NOW.plusDays(6)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(request.getStatus()).isEqualTo(ContactRequestStatus.DENIED);
        assertThat(request.getRequestCount()).isEqualTo((short) 1);
    }

    @Test
    @DisplayName("재요청에서 동의했으면 PROVIDED로 바뀌고 처음 요청 시각은 그대로다")
    void requestAgainProvided() {
        ContactRequest request = request(null);
        LocalDateTime later = NOW.plusDays(8);

        request.requestAgain(EMAIL, later);

        assertThat(request.getStatus()).isEqualTo(ContactRequestStatus.PROVIDED);
        assertThat(request.getProvidedEmail()).isEqualTo(EMAIL);
        assertThat(request.getRequestCount()).isEqualTo((short) 2);
        assertThat(request.getRequestedAt()).isEqualTo(NOW);
        assertThat(request.getLastRequestedAt()).isEqualTo(later);
    }

    @Test
    @DisplayName("재요청까지 거절되면 끝나고 더 요청할 수 없다")
    void deniedTwice() {
        ContactRequest request = request(null);
        request.requestAgain(null, NOW.plusDays(7));

        assertThat(request.getStatus()).isEqualTo(ContactRequestStatus.DENIED);
        assertThat(request.isFinished()).isTrue();
        assertThat(request.canRequestAgainAt()).isNull();
        assertThat(request.canRequestAgain(NOW.plusDays(30))).isFalse();
    }
}
