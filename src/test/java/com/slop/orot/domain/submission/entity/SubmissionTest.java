package com.slop.orot.domain.submission.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class SubmissionTest {

    private static final LocalDateTime DEADLINE = LocalDateTime.of(2026, 12, 20, 18, 0);

    @Test
    @DisplayName("작성 중인 풀이는 마감 시각이 되는 순간부터 만료로 본다")
    void isExpired_draft() {
        Submission submission = submissionOf(SubmissionStatus.DRAFT);

        assertThat(submission.isExpired(DEADLINE.minusNanos(1))).isFalse();
        assertThat(submission.isExpired(DEADLINE)).isTrue();
    }

    @Test
    @DisplayName("만료 처리된 풀이는 계속 만료로 본다")
    void isExpired_expired() {
        assertThat(submissionOf(SubmissionStatus.EXPIRED).isExpired(DEADLINE.plusDays(1))).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = SubmissionStatus.class, mode = EnumSource.Mode.EXCLUDE, names = {"DRAFT", "EXPIRED"})
    @DisplayName("제출했거나 취소한 풀이는 마감이 지나도 만료가 아니다")
    void isExpired_otherStatus(SubmissionStatus status) {
        assertThat(submissionOf(status).isExpired(DEADLINE.plusDays(1))).isFalse();
    }

    private Submission submissionOf(SubmissionStatus status) {
        Submission submission = Submission.builder().deadlineAt(DEADLINE).build();
        ReflectionTestUtils.setField(submission, "status", status);
        return submission;
    }
}
