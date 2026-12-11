package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PracticeSubmissionServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long PROBLEM_ID = 7L;

    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;

    @Mock
    private PracticeProblemRepository practiceProblemRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PracticeSubmissionService practiceSubmissionService;

    @Test
    @DisplayName("제출하면 평가 중 상태로 저장하고 ID를 돌려준다")
    void submit_savesAsEvaluating() {
        User user = User.builder().nickname("범수").build();
        PracticeProblem problem = problemOf(Difficulty.BEGINNER);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        given(practiceProblemRepository.findPublishedById(PROBLEM_ID)).willReturn(Optional.of(problem));
        given(practiceSubmissionRepository.save(any(PracticeSubmission.class))).willAnswer(invocation -> {
            PracticeSubmission saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "practiceSubmissionId", 31L);
            return saved;
        });

        PracticeSubmissionCreateResponse response =
                practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("## 원인\n인덱스가 없다"));

        assertThat(response.practiceSubmissionId()).isEqualTo(31L);
        assertThat(response.status()).isEqualTo(PracticeSubmissionStatus.EVALUATING);

        ArgumentCaptor<PracticeSubmission> captor = ArgumentCaptor.forClass(PracticeSubmission.class);
        verify(practiceSubmissionRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(user);
        assertThat(captor.getValue().getPracticeProblem()).isSameAs(problem);
        assertThat(captor.getValue().getContent()).isEqualTo("## 원인\n인덱스가 없다");
        assertThat(captor.getValue().getTotalScore()).isNull();
        assertThat(captor.getValue().getPassed()).isNull();
    }

    @Test
    @DisplayName("참여자가 아니면 ACCESS_DENIED이고 저장하지 않는다")
    void submit_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("답안")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceSubmissionRepository, never()).save(any());
    }

    @Test
    @DisplayName("없거나 공개 전인 문제에는 PRACTICE_PROBLEM_NOT_FOUND이고 저장하지 않는다")
    void submit_unpublished_throwsNotFound() {
        given(userRepository.findByMember_MemberId(MEMBER_ID))
                .willReturn(Optional.of(User.builder().nickname("범수").build()));
        given(practiceProblemRepository.findPublishedById(PROBLEM_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("답안")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND);
        verify(practiceSubmissionRepository, never()).save(any());
    }

    @Test
    @DisplayName("답안이 난이도의 최대 글자 수와 같으면 저장한다")
    void submit_atMaxLength_saves() {
        given(userRepository.findByMember_MemberId(MEMBER_ID))
                .willReturn(Optional.of(User.builder().nickname("범수").build()));
        given(practiceProblemRepository.findPublishedById(PROBLEM_ID))
                .willReturn(Optional.of(problemOf(Difficulty.BEGINNER)));

        practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("가".repeat(3000)));

        verify(practiceSubmissionRepository).save(any(PracticeSubmission.class));
    }

    @Test
    @DisplayName("답안이 난이도의 최대 글자 수를 넘으면 PRACTICE_ANSWER_TOO_LONG이고 저장하지 않는다")
    void submit_overMaxLength_throwsTooLong() {
        given(userRepository.findByMember_MemberId(MEMBER_ID))
                .willReturn(Optional.of(User.builder().nickname("범수").build()));
        given(practiceProblemRepository.findPublishedById(PROBLEM_ID))
                .willReturn(Optional.of(problemOf(Difficulty.BEGINNER)));

        assertThatThrownBy(() -> practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("가".repeat(3001))))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_ANSWER_TOO_LONG);
        verify(practiceSubmissionRepository, never()).save(any());
    }

    @Test
    @DisplayName("같은 길이의 답안도 난이도가 높으면 받는다")
    void submit_longerLimitForHarderProblem() {
        given(userRepository.findByMember_MemberId(MEMBER_ID))
                .willReturn(Optional.of(User.builder().nickname("범수").build()));
        given(practiceProblemRepository.findPublishedById(PROBLEM_ID))
                .willReturn(Optional.of(problemOf(Difficulty.ADVANCED)));

        practiceSubmissionService.submit(MEMBER_ID, PROBLEM_ID, requestOf("가".repeat(8000)));

        verify(practiceSubmissionRepository).save(any(PracticeSubmission.class));
    }

    @Test
    @DisplayName("비었거나 공백뿐인 답안은 검증에서 걸린다")
    void blankContent_failsValidation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertThat(validator.validate(requestOf(null))).hasSize(1);
        assertThat(validator.validate(requestOf(""))).hasSize(1);
        assertThat(validator.validate(requestOf("  \n\t "))).hasSize(1);
        assertThat(validator.validate(requestOf("답안"))).isEmpty();
    }

    private static PracticeProblem problemOf(Difficulty difficulty) {
        return PracticeProblem.builder().difficulty(difficulty).build();
    }

    private static PracticeSubmissionCreateRequest requestOf(String content) {
        return new PracticeSubmissionCreateRequest(content);
    }
}
