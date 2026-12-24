package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.practice.dto.PracticeConditionCheckResponse;
import com.slop.orot.domain.practice.dto.PracticeEvaluationResponse;
import com.slop.orot.domain.practice.dto.PracticeModelAnswerItemResponse;
import com.slop.orot.domain.practice.dto.PracticeProblemResponse;
import com.slop.orot.domain.practice.dto.PracticeRegradeResponse;
import com.slop.orot.domain.practice.dto.PracticeScoreResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionDetailResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionSummaryResponse;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeCondition;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.event.PracticeGradingRequestedEvent;
import com.slop.orot.domain.practice.entity.Verdict;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.dto.PointRewardResponse;
import com.slop.orot.domain.village.service.PointRewardService;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PracticeSubmissionServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long PROBLEM_ID = 7L;
    private static final Long USER_ID = 3L;
    private static final Long OTHER_USER_ID = 4L;
    private static final Long SUBMISSION_ID = 31L;
    private static final LocalDateTime SUBMITTED_AT = LocalDateTime.of(2026, 12, 10, 14, 0);
    private static final LocalDateTime EVALUATED_AT = LocalDateTime.of(2026, 12, 10, 14, 1);

    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;

    @Mock
    private PracticeProblemRepository practiceProblemRepository;

    @Mock
    private PracticeScoreRepository practiceScoreRepository;

    @Mock
    private PracticeCriteriaRepository practiceCriteriaRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PracticeProblemService practiceProblemService;

    @Mock
    private PointRewardService pointRewardService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private PracticeSubmissionService practiceSubmissionService;

    @Test
    @DisplayName("제출하면 평가 중 상태로 저장하고 ID를 돌려주며 채점 시작을 알린다")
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
        verify(applicationEventPublisher).publishEvent(new PracticeGradingRequestedEvent(31L));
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
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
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

    @Test
    @DisplayName("채점이 끝난 풀이는 총점, 통과 여부, 항목별 결과를 돌려준다")
    void getEvaluation_done_returnsScores() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        PracticeProblem problem = submission.getPracticeProblem();
        PracticeCriteria find = findCriteriaOf(problem);
        PracticeCriteria judge = judgeCriteriaOf(problem);
        given(practiceScoreRepository.findWithCriteriaBySubmission(submission)).willReturn(List.of(
                PracticeScore.builder().practiceSubmission(submission).practiceCriteria(find)
                        .verdict(Verdict.MET).score(40).reason("지연 구간을 찾았다").build(),
                PracticeScore.builder().practiceSubmission(submission).practiceCriteria(judge)
                        .verdict(Verdict.PARTIAL).score(30).reason("원인만 적었다")
                        .checks(List.of(
                                new ConditionCheck(1, true, List.of("인덱스가 없다")),
                                new ConditionCheck(2, false, List.of())))
                        .build()));

        PointRewardResponse reward = new PointRewardResponse(10, null);
        given(pointRewardService.findReward(submission)).willReturn(reward);

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.reward()).isEqualTo(reward);
        assertThat(response.status()).isEqualTo(PracticeSubmissionStatus.DONE);
        assertThat(response.totalScore()).isEqualTo(70);
        assertThat(response.passScore()).isEqualTo(60);
        assertThat(response.passed()).isTrue();
        assertThat(response.summary()).isEqualTo("해결 방법이 빠졌다");
        assertThat(response.evaluatedAt()).isEqualTo(EVALUATED_AT);
        assertThat(response.items()).extracting(PracticeScoreResponse::practiceCriteriaId).containsExactly(1L, 2L);
        assertThat(response.items()).extracting(PracticeScoreResponse::score).containsExactly(40, 30);
        assertThat(response.items()).extracting(PracticeScoreResponse::maxScore).containsExactly(40, 60);
        assertThat(response.items()).extracting(PracticeScoreResponse::verdict)
                .containsExactly(Verdict.MET, Verdict.PARTIAL);
        assertThat(response.items().get(1).reason()).isEqualTo("원인만 적었다");
    }

    @Test
    @DisplayName("만점 풀이의 총평과 근거에서는 모자라다고 쓴 문장을 빼고 돌려준다")
    void getEvaluation_fullScore_hidesShortcomings() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        ReflectionTestUtils.setField(submission, "summary", "원인을 잘 짚었어요. 다만 근거는 조금 부족해요.");
        given(practiceScoreRepository.findWithCriteriaBySubmission(submission)).willReturn(List.of(
                PracticeScore.builder().practiceSubmission(submission)
                        .practiceCriteria(findCriteriaOf(submission.getPracticeProblem()))
                        .verdict(Verdict.MET).score(40).reason("값을 찾았어요. 다만 단위는 적지 않았어요.").build()));

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.summary()).isEqualTo("원인을 잘 짚었어요.");
        assertThat(response.items().getFirst().reason()).isEqualTo("값을 찾았어요.");
    }

    @Test
    @DisplayName("판단 항목은 조건 문장과 충족 여부를 함께 보여 주고, 찾기 항목은 조건별 결과가 없다")
    void getEvaluation_done_showsConditionSentences() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        PracticeProblem problem = submission.getPracticeProblem();
        given(practiceScoreRepository.findWithCriteriaBySubmission(submission)).willReturn(List.of(
                PracticeScore.builder().practiceSubmission(submission).practiceCriteria(findCriteriaOf(problem))
                        .verdict(Verdict.MET).score(40).reason("근거").build(),
                PracticeScore.builder().practiceSubmission(submission).practiceCriteria(judgeCriteriaOf(problem))
                        .verdict(Verdict.PARTIAL).score(30).reason("근거")
                        .checks(List.of(
                                new ConditionCheck(1, true, List.of("인덱스가 없다")),
                                new ConditionCheck(2, false, List.of())))
                        .build()));

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.items().get(0).checks()).isNull();
        assertThat(response.items().get(1).checks()).containsExactly(
                new PracticeConditionCheckResponse(1, "인덱스가 없다는 점을 말한다", null, true, List.of("인덱스가 없다")),
                new PracticeConditionCheckResponse(2, "인덱스 추가를 제안한다", null, false, List.of()));
    }

    @Test
    @DisplayName("채점이 끝나지 않은 풀이는 상태만 돌려준다")
    void getEvaluation_notDone_returnsStatusOnly() {
        givenUser(USER_ID);

        givenSubmission(USER_ID, PracticeSubmissionStatus.EVALUATING);
        assertThat(practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID)).isEqualTo(
                new PracticeEvaluationResponse(PracticeSubmissionStatus.EVALUATING, null, null, null, null, null, null,
                        null, null));

        givenSubmission(USER_ID, PracticeSubmissionStatus.FAILED);
        assertThat(practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID)).isEqualTo(
                new PracticeEvaluationResponse(PracticeSubmissionStatus.FAILED, null, null, null, null, null, null,
                        null, null));

        verify(practiceScoreRepository, never()).findWithCriteriaBySubmission(any());
    }

    @Test
    @DisplayName("다른 참여자의 풀이를 조회하면 ACCESS_DENIED")
    void getEvaluation_othersSubmission_throwsAccessDenied() {
        givenUser(USER_ID);
        givenSubmission(OTHER_USER_ID, PracticeSubmissionStatus.DONE);

        assertThatThrownBy(() -> practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThatThrownBy(() -> practiceSubmissionService.get(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceScoreRepository, never()).findWithCriteriaBySubmission(any());
    }

    @Test
    @DisplayName("없는 풀이를 조회하면 PRACTICE_SUBMISSION_NOT_FOUND")
    void getEvaluation_missing_throwsNotFound() {
        givenUser(USER_ID);
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND);
        assertThatThrownBy(() -> practiceSubmissionService.get(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND);
    }

    @Test
    @DisplayName("참여자가 아니면 조회는 모두 ACCESS_DENIED이고 풀이를 읽지 않는다")
    void query_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThatThrownBy(() -> practiceSubmissionService.get(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThatThrownBy(() -> practiceSubmissionService.getList(MEMBER_ID, listRequest(null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceSubmissionRepository, never()).findWithProblemById(any());
        verify(practiceSubmissionRepository, never()).findPageByUserId(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("이력 상세는 문제, 제출한 답안, 평가 결과를 함께 돌려준다")
    void get_returnsProblemContentAndEvaluation() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.EVALUATING);
        PracticeProblemResponse problemResponse = new PracticeProblemResponse(PROBLEM_ID, "느린 주문 조회 API",
                "상황", "요구사항", 1L, "백엔드", Difficulty.BEGINNER, 30, 60, 3000, List.of());
        given(practiceProblemService.toResponse(submission.getPracticeProblem())).willReturn(problemResponse);

        PracticeSubmissionDetailResponse response = practiceSubmissionService.get(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.practiceSubmissionId()).isEqualTo(SUBMISSION_ID);
        assertThat(response.problem()).isSameAs(problemResponse);
        assertThat(response.content()).isEqualTo("인덱스가 없다. 3020ms가 걸린다.");
        assertThat(response.submittedAt()).isEqualTo(SUBMITTED_AT);
        assertThat(response.evaluation().status()).isEqualTo(PracticeSubmissionStatus.EVALUATING);
    }

    @Test
    @DisplayName("이력 목록은 본인의 풀이를 거를 조건, 페이지와 함께 조회해 요약으로 돌려준다")
    void getList_returnsSummariesAndPageInfo() {
        givenUser(USER_ID);
        PracticeSubmission submission = submissionOf(USER_ID, PracticeSubmissionStatus.DONE);
        given(practiceSubmissionRepository.findPageByUserId(
                eq(USER_ID), eq(1L), eq(Difficulty.BEGINNER), eq(true), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(submission), PageRequest.of(2, 5), 11));

        PracticeSubmissionListResponse response = practiceSubmissionService.getList(MEMBER_ID,
                new PracticeSubmissionListRequest(1L, Difficulty.BEGINNER, true, 2, 5));

        assertThat(response.items()).containsExactly(new PracticeSubmissionSummaryResponse(
                SUBMISSION_ID, PROBLEM_ID, "느린 주문 조회 API", "백엔드", Difficulty.BEGINNER,
                PracticeSubmissionStatus.DONE, 70, true, SUBMITTED_AT));
        assertThat(response.page()).isEqualTo(2);
        assertThat(response.size()).isEqualTo(5);
        assertThat(response.totalElements()).isEqualTo(11);
        assertThat(response.totalPages()).isEqualTo(3);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(practiceSubmissionRepository).findPageByUserId(
                eq(USER_ID), eq(1L), eq(Difficulty.BEGINNER), eq(true), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    @DisplayName("페이지 번호와 크기를 보내지 않으면 첫 페이지를 20개씩 조회한다")
    void getList_defaultsToFirstPageOfTwenty() {
        givenUser(USER_ID);
        given(practiceSubmissionRepository.findPageByUserId(eq(USER_ID), any(), any(), any(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        PracticeSubmissionListResponse response =
                practiceSubmissionService.getList(MEMBER_ID, listRequest(null, null));

        assertThat(response.items()).isEmpty();
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isZero();

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(practiceSubmissionRepository).findPageByUserId(eq(USER_ID), any(), any(), any(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("페이지 번호가 음수거나 크기가 1~100을 벗어나면 검증에서 걸린다")
    void listRequest_outOfRange_failsValidation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertThat(validator.validate(listRequest(-1, 20))).hasSize(1);
        assertThat(validator.validate(listRequest(0, 0))).hasSize(1);
        assertThat(validator.validate(listRequest(0, 101))).hasSize(1);
        assertThat(validator.validate(listRequest(0, 100))).isEmpty();
        assertThat(validator.validate(listRequest(null, null))).isEmpty();
    }

    @Test
    @DisplayName("채점에 실패한 본인 풀이를 다시 채점하면 평가 중으로 되돌리고 채점 시작을 알린다")
    void regrade_failedSubmission_returnsToEvaluating() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenLockedSubmission(USER_ID, PracticeSubmissionStatus.FAILED);

        PracticeRegradeResponse response = practiceSubmissionService.regrade(MEMBER_ID, SUBMISSION_ID);

        assertThat(response).isEqualTo(new PracticeRegradeResponse(SUBMISSION_ID, PracticeSubmissionStatus.EVALUATING));
        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.EVALUATING);
        assertThat(submission.getContent()).isEqualTo("인덱스가 없다. 3020ms가 걸린다.");
        verify(applicationEventPublisher).publishEvent(new PracticeGradingRequestedEvent(SUBMISSION_ID));
    }

    @Test
    @DisplayName("평가 중이거나 채점이 끝난 풀이를 다시 채점하면 PRACTICE_REGRADE_NOT_ALLOWED이고 채점을 시작하지 않는다")
    void regrade_notFailed_throwsNotAllowed() {
        givenUser(USER_ID);

        for (PracticeSubmissionStatus status
                : List.of(PracticeSubmissionStatus.EVALUATING, PracticeSubmissionStatus.DONE)) {
            PracticeSubmission submission = givenLockedSubmission(USER_ID, status);

            assertThatThrownBy(() -> practiceSubmissionService.regrade(MEMBER_ID, SUBMISSION_ID))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_REGRADE_NOT_ALLOWED);
            assertThat(submission.getStatus()).isEqualTo(status);
        }

        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("다른 참여자의 풀이를 다시 채점하면 ACCESS_DENIED이고 상태를 바꾸지 않는다")
    void regrade_othersSubmission_throwsAccessDenied() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenLockedSubmission(OTHER_USER_ID, PracticeSubmissionStatus.FAILED);

        assertThatThrownBy(() -> practiceSubmissionService.regrade(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.FAILED);
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("없는 풀이를 다시 채점하면 PRACTICE_SUBMISSION_NOT_FOUND")
    void regrade_missing_throwsNotFound() {
        givenUser(USER_ID);
        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.regrade(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND);
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("참여자가 아니면 다시 채점은 ACCESS_DENIED이고 풀이를 읽지 않는다")
    void regrade_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceSubmissionService.regrade(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceSubmissionRepository, never()).findByIdForUpdate(any());
    }

    @Test
    @DisplayName("통과하지 못한 문제는 채점이 끝나도 정답과 해설을 주지 않는다")
    void getEvaluation_neverPassed_hidesModelAnswer() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        ReflectionTestUtils.setField(submission, "passed", false);
        given(practiceSubmissionRepository.existsByUserAndPracticeProblemAndPassedTrue(
                submission.getUser(), submission.getPracticeProblem())).willReturn(false);

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.modelAnswer()).isNull();
        verify(practiceCriteriaRepository, never()).findByPracticeProblemOrderByPracticeCriteriaIdAsc(any());
    }

    @Test
    @DisplayName("통과한 적이 있는 문제는 예전에 미달한 풀이에도 정답과 해설을 준다")
    void getEvaluation_passedBefore_showsModelAnswer() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        PracticeProblem problem = submission.getPracticeProblem();
        ReflectionTestUtils.setField(submission, "passed", false);
        given(practiceSubmissionRepository.existsByUserAndPracticeProblemAndPassedTrue(
                submission.getUser(), problem)).willReturn(true);
        given(practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem))
                .willReturn(List.of(findCriteriaOf(problem), judgeCriteriaOf(problem)));

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.modelAnswer().explanation()).isEqualTo("- 가장 느린 쿼리는 3020ms다");
        assertThat(response.modelAnswer().items()).extracting(PracticeModelAnswerItemResponse::expectedValue)
                .containsExactly("3020", null);
        assertThat(response.modelAnswer().items().get(0).conditions()).isNull();
        assertThat(response.modelAnswer().items().get(1).conditions())
                .containsExactly("인덱스가 없다는 점을 말한다", "인덱스 추가를 제안한다");
    }

    @Test
    @DisplayName("조건에 확인하는 이유가 저장되어 있으면 조건별 결과에 함께 담는다")
    void getEvaluation_done_showsConditionReason() {
        givenUser(USER_ID);
        PracticeSubmission submission = givenSubmission(USER_ID, PracticeSubmissionStatus.DONE);
        PracticeCriteria judge = judgeCriteriaOf(submission.getPracticeProblem());
        ReflectionTestUtils.setField(judge, "conditions", List.of(
                new PracticeCondition("인덱스가 없다는 점을 말한다", "원인을 알아야 고칠 곳을 정할 수 있어요."),
                PracticeCondition.from("인덱스 추가를 제안한다")));
        given(practiceScoreRepository.findWithCriteriaBySubmission(submission)).willReturn(List.of(
                PracticeScore.builder().practiceSubmission(submission).practiceCriteria(judge)
                        .verdict(Verdict.NONE).score(0).reason("근거")
                        .checks(List.of(
                                new ConditionCheck(1, false, List.of()),
                                new ConditionCheck(2, false, List.of())))
                        .build()));

        PracticeEvaluationResponse response = practiceSubmissionService.getEvaluation(MEMBER_ID, SUBMISSION_ID);

        assertThat(response.items().get(0).checks())
                .extracting(PracticeConditionCheckResponse::conditionReason)
                .containsExactly("원인을 알아야 고칠 곳을 정할 수 있어요.", null);
    }

    @Test
    @DisplayName("항목별 결과에는 찾기 항목의 정답 값이, 평가 결과 바로 아래에는 출제 의도가 없다")
    void evaluationResponse_hasNoHiddenFields() {
        // 정답과 해설은 통과한 참여자에게만 채우는 modelAnswer 안에만 있어야 한다
        assertThat(componentNames(PracticeScoreResponse.class))
                .doesNotContain("expectedValue", "conditions", "intent", "formula");
        assertThat(componentNames(PracticeEvaluationResponse.class))
                .doesNotContain("expectedValue", "intent", "formula");
    }

    private void givenUser(Long userId) {
        User user = User.builder().nickname("범수").build();
        ReflectionTestUtils.setField(user, "userId", userId);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
    }

    private PracticeSubmission givenSubmission(Long ownerUserId, PracticeSubmissionStatus status) {
        PracticeSubmission submission = submissionOf(ownerUserId, status);
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));
        return submission;
    }

    private PracticeSubmission givenLockedSubmission(Long ownerUserId, PracticeSubmissionStatus status) {
        PracticeSubmission submission = submissionOf(ownerUserId, status);
        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.of(submission));
        return submission;
    }

    // 문제는 통과 기준 60점, 풀이는 status가 DONE일 때만 70점·통과로 채점된 것으로 만든다
    private static PracticeSubmission submissionOf(Long ownerUserId, PracticeSubmissionStatus status) {
        Field field = Field.builder().fieldName("백엔드").build();
        PracticeProblem problem = PracticeProblem.builder()
                .field(field)
                .difficulty(Difficulty.BEGINNER)
                .title("느린 주문 조회 API")
                .passScore(60)
                .intent("- 가장 느린 쿼리는 3020ms다")
                .build();
        ReflectionTestUtils.setField(problem, "practiceProblemId", PROBLEM_ID);

        User owner = User.builder().nickname("범수").build();
        ReflectionTestUtils.setField(owner, "userId", ownerUserId);

        PracticeSubmission submission = PracticeSubmission.builder()
                .practiceProblem(problem)
                .user(owner)
                .content("인덱스가 없다. 3020ms가 걸린다.")
                .build();
        ReflectionTestUtils.setField(submission, "practiceSubmissionId", SUBMISSION_ID);
        ReflectionTestUtils.setField(submission, "createdAt", SUBMITTED_AT);
        ReflectionTestUtils.setField(submission, "status", status);
        if (status == PracticeSubmissionStatus.DONE) {
            ReflectionTestUtils.setField(submission, "totalScore", 70);
            ReflectionTestUtils.setField(submission, "passed", true);
            ReflectionTestUtils.setField(submission, "summary", "해결 방법이 빠졌다");
            ReflectionTestUtils.setField(submission, "evaluatedAt", EVALUATED_AT);
        }
        return submission;
    }

    private static PracticeCriteria findCriteriaOf(PracticeProblem problem) {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("가장 느린 쿼리의 실행 시간을 찾았는가")
                .expectedValue("3020")
                .maxScore(40)
                .build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", 1L);
        return criteria;
    }

    private static PracticeCriteria judgeCriteriaOf(PracticeProblem problem) {
        PracticeCriteria criteria = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("원인과 해결 방법을 설명했는가")
                .conditions(List.of("인덱스가 없다는 점을 말한다", "인덱스 추가를 제안한다"))
                .maxScore(60)
                .build();
        ReflectionTestUtils.setField(criteria, "practiceCriteriaId", 2L);
        return criteria;
    }

    private static PracticeSubmissionListRequest listRequest(Integer page, Integer size) {
        return new PracticeSubmissionListRequest(null, null, null, page, size);
    }

    private static List<String> componentNames(Class<? extends Record> recordType) {
        return Arrays.stream(recordType.getRecordComponents()).map(RecordComponent::getName).toList();
    }

    private static PracticeProblem problemOf(Difficulty difficulty) {
        return PracticeProblem.builder().difficulty(difficulty).build();
    }

    private static PracticeSubmissionCreateRequest requestOf(String content) {
        return new PracticeSubmissionCreateRequest(content);
    }
}
