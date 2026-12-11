package com.slop.orot.domain.submission.support;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AnonymousNoGeneratorTest {

    private static final String FORMAT = "^ANON-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{8}$";

    @Mock
    private SubmissionRepository submissionRepository;

    @InjectMocks
    private AnonymousNoGenerator anonymousNoGenerator;

    @Test
    @DisplayName("익명 번호는 ANON- 뒤에 헷갈리는 글자를 뺀 8자리이고 DB 컬럼(20자)에 들어간다")
    void generate_format() {
        given(submissionRepository.existsByAnonymousNo(anyString())).willReturn(false);

        String anonymousNo = anonymousNoGenerator.generate();

        assertThat(anonymousNo).matches(FORMAT);
        assertThat(anonymousNo.length()).isLessThanOrEqualTo(20);
    }

    @Test
    @DisplayName("부를 때마다 다른 번호가 나온다")
    void generate_differentEachTime() {
        given(submissionRepository.existsByAnonymousNo(anyString())).willReturn(false);

        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            numbers.add(anonymousNoGenerator.generate());
        }

        assertThat(numbers).hasSize(1000);
    }

    @Test
    @DisplayName("이미 쓰인 번호가 뽑히면 다시 뽑는다")
    void generate_retriesOnDuplicate() {
        given(submissionRepository.existsByAnonymousNo(anyString())).willReturn(true, true, false);

        String anonymousNo = anonymousNoGenerator.generate();

        assertThat(anonymousNo).matches(FORMAT);
        verify(submissionRepository, times(3)).existsByAnonymousNo(anyString());
    }

    @Test
    @DisplayName("정해진 횟수 동안 계속 겹치면 실패한다")
    void generate_failsAfterMaxAttempts() {
        given(submissionRepository.existsByAnonymousNo(anyString())).willReturn(true);

        assertThatThrownBy(() -> anonymousNoGenerator.generate())
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ANONYMOUS_NO_GENERATION_FAILED);
        verify(submissionRepository, times(AnonymousNoGenerator.MAX_ATTEMPTS)).existsByAnonymousNo(anyString());
    }

    @Test
    @DisplayName("issueTo는 풀이에 번호를 붙이고, 다시 부르면 새 번호로 바꾼다")
    void issueTo_assignsNewNumber() {
        given(submissionRepository.existsByAnonymousNo(anyString())).willReturn(false);
        Submission submission = Submission.builder()
                .deadlineAt(LocalDateTime.now().plusDays(1))
                .build();

        String first = anonymousNoGenerator.issueTo(submission);
        assertThat(submission.getAnonymousNo()).isEqualTo(first);

        String second = anonymousNoGenerator.issueTo(submission);
        assertThat(second).isNotEqualTo(first);
        assertThat(submission.getAnonymousNo()).isEqualTo(second);
    }

    @Test
    @DisplayName("빈 익명 번호는 붙일 수 없다")
    void assignAnonymousNo_rejectsBlank() {
        Submission submission = Submission.builder()
                .deadlineAt(LocalDateTime.now().plusDays(1))
                .build();

        assertThatThrownBy(() -> submission.assignAnonymousNo(" "))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
        assertThat(submission.getAnonymousNo()).isNull();
    }
}
