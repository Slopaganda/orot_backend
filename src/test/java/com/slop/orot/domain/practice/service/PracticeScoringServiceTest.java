package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.entity.Verdict;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeHiddenValueMasker;
import com.slop.orot.domain.practice.support.PracticeScoreCalculator;
import com.slop.orot.domain.statistics.event.PracticeEvaluationCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PracticeScoringServiceTest {

    private static final Long SUBMISSION_ID = 31L;
    private static final Long FIND_ID = 1L;
    private static final Long JUDGE_ID = 2L;
    private static final String CONTENT = "평균 응답이 3200ms다. user_id에 인덱스를 추가한다.";

    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;

    @Mock
    private PracticeCriteriaRepository practiceCriteriaRepository;

    @Mock
    private PracticeScoreRepository practiceScoreRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Captor
    private ArgumentCaptor<List<PracticeScore>> scoresCaptor;

    private PracticeScoringService practiceScoringService;

    private PracticeProblem problem;
    private PracticeSubmission submission;

    @BeforeEach
    void setUp() {
        practiceScoringService = new PracticeScoringService(practiceSubmissionRepository,
                practiceCriteriaRepository, practiceScoreRepository, new PracticeScoreCalculator(),
                new PracticeHiddenValueMasker(), eventPublisher);

        problem = PracticeProblem.builder().passScore(70).build();
        submission = PracticeSubmission.builder().practiceProblem(problem).content(CONTENT).build();
    }

    @Test
    @DisplayName("항목 점수를 더해 총점을 구하고 채점 완료로 기록한다")
    void score_sumsScoresAndCompletes() {
        givenSubmissionAndCriteria();

        // FIND 40점 + JUDGE 60점 중 2개 조건에서 1개 충족(30점) = 70점
        practiceScoringService.score(SUBMISSION_ID, List.of(
                new PracticeJudgment(FIND_ID, true, null, "응답 시간을 찾았다"),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, true, List.of("user_id에 인덱스를 추가한다")),
                        new ConditionCheck(2, false, List.of())), "해결 방법만 적었다")), "확인 방법이 빠졌다");

        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.DONE);
        assertThat(submission.getTotalScore()).isEqualTo(70);
        assertThat(submission.getSummary()).isEqualTo("확인 방법이 빠졌다");
        assertThat(submission.getEvaluatedAt()).isNotNull();

        verify(practiceScoreRepository).saveAll(scoresCaptor.capture());
        assertThat(scoresCaptor.getValue()).extracting(PracticeScore::getScore).containsExactly(40, 30);
        assertThat(scoresCaptor.getValue()).extracting(PracticeScore::getVerdict)
                .containsExactly(Verdict.MET, Verdict.PARTIAL);
    }

    @Test
    @DisplayName("답안에 없는 정답 값이 든 문장은 판정 근거와 총평에서 빼고 저장한다")
    void score_masksHiddenValue() {
        submission = PracticeSubmission.builder().practiceProblem(problem).content("user_id에 인덱스를 추가한다.").build();
        givenSubmissionAndCriteria();

        practiceScoringService.score(SUBMISSION_ID, List.of(
                new PracticeJudgment(FIND_ID, false, null, "원인만 적었다. 3200ms를 찾지 못했다."),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, true, List.of("user_id에 인덱스를 추가한다")),
                        new ConditionCheck(2, false, List.of())), "해결 방법만 적었다")), "해결 방법은 좋다. 평균 3200 ms를 놓쳤다.");

        assertThat(submission.getSummary()).isEqualTo("해결 방법은 좋다.");
        verify(practiceScoreRepository).saveAll(scoresCaptor.capture());
        assertThat(scoresCaptor.getValue()).extracting(PracticeScore::getReason)
                .containsExactly("원인만 적었다.", "해결 방법만 적었다");
        assertThat(scoresCaptor.getValue()).extracting(PracticeScore::getScore).containsExactly(0, 30);
    }

    @Test
    @DisplayName("총점이 통과 기준 점수와 같으면 통과다")
    void score_totalEqualsPassScore_passes() {
        givenSubmissionAndCriteria();

        practiceScoringService.score(SUBMISSION_ID, judgments(true, true, false), "총평");

        assertThat(submission.getTotalScore()).isEqualTo(70);
        assertThat(submission.getPassed()).isTrue();
        verify(eventPublisher).publishEvent(new PracticeEvaluationCompletedEvent(SUBMISSION_ID));
    }

    @Test
    @DisplayName("총점이 통과 기준 점수보다 낮으면 통과하지 못한다")
    void score_totalBelowPassScore_fails() {
        givenSubmissionAndCriteria();

        practiceScoringService.score(SUBMISSION_ID, judgments(false, true, true), "총평");

        assertThat(submission.getTotalScore()).isEqualTo(60);
        assertThat(submission.getPassed()).isFalse();
        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.DONE);
        verify(eventPublisher).publishEvent(new PracticeEvaluationCompletedEvent(SUBMISSION_ID));
        verify(eventPublisher).publishEvent(new PracticeEvaluationCompletedEvent(SUBMISSION_ID));
    }

    @Test
    @DisplayName("판정이 평가 항목과 하나씩 맞지 않으면 아무것도 저장하지 않는다")
    void score_judgmentMismatch_savesNothing() {
        givenSubmissionAndCriteria();
        PracticeJudgment find = new PracticeJudgment(FIND_ID, true, null, "근거");

        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, List.of(find), "총평"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, List.of(find, find), "총평"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.EVALUATING);
        verify(practiceScoreRepository, never()).saveAll(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("총평이 없으면 채점하지 않는다")
    void score_blankSummary_throws() {
        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.of(submission));

        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, judgments(true, true, true), " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.EVALUATING);
    }

    @Test
    @DisplayName("이미 채점이 끝난 풀이는 다시 채점하지 않는다")
    void score_alreadyDone_throws() {
        givenSubmissionAndCriteria();
        practiceScoringService.score(SUBMISSION_ID, judgments(true, true, true), "총평");

        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, judgments(false, false, false), "다른 총평"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(submission.getTotalScore()).isEqualTo(100);
    }

    @Test
    @DisplayName("채점 실패로 기록한 풀이는 답안이 남아 있고 다시 채점할 수 있다")
    void fail_thenScoreAgain() {
        givenSubmissionAndCriteria();

        practiceScoringService.fail(SUBMISSION_ID);

        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.FAILED);
        assertThat(submission.getContent()).isEqualTo(CONTENT);
        assertThat(submission.getTotalScore()).isNull();

        practiceScoringService.score(SUBMISSION_ID, judgments(true, true, true), "총평");

        assertThat(submission.getStatus()).isEqualTo(PracticeSubmissionStatus.DONE);
        assertThat(submission.getTotalScore()).isEqualTo(100);
    }

    @Test
    @DisplayName("없는 풀이는 채점하지 않는다")
    void score_missingSubmission_throws() {
        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, judgments(true, true, true), "총평"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> practiceScoringService.fail(SUBMISSION_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void givenSubmissionAndCriteria() {
        PracticeCriteria find = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("평균 응답 시간을 찾는다")
                .expectedValue("3200ms")
                .maxScore(40)
                .build();
        PracticeCriteria judge = PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("해결 방법을 설명한다")
                .conditions(List.of("해결 방법을 적는다", "확인 방법을 적는다"))
                .maxScore(60)
                .build();
        ReflectionTestUtils.setField(find, "practiceCriteriaId", FIND_ID);
        ReflectionTestUtils.setField(judge, "practiceCriteriaId", JUDGE_ID);

        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.of(submission));
        given(practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem))
                .willReturn(List.of(find, judge));
    }

    @Test
    void 항목점수_저장에_실패하면_완료_이벤트를_발행하지_않는다() {
        givenSubmissionAndCriteria();
        given(practiceScoreRepository.saveAll(any())).willThrow(new IllegalStateException("저장 실패"));
        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, judgments(true, true, true), "총평"))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void 채점_오류_기록은_완료_이벤트를_발행하지_않는다() {
        given(practiceSubmissionRepository.findByIdForUpdate(SUBMISSION_ID)).willReturn(Optional.of(submission));
        practiceScoringService.fail(SUBMISSION_ID);
        verifyNoInteractions(eventPublisher);
    }

    // FIND 40점, JUDGE 60점(조건 2개). 인자는 FIND를 찾았는지와 JUDGE의 조건별 충족 여부
    private static List<PracticeJudgment> judgments(boolean found, boolean firstMet, boolean secondMet) {
        return List.of(
                new PracticeJudgment(FIND_ID, found, null, "근거"),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, firstMet, List.of("user_id에 인덱스를 추가한다")),
                        new ConditionCheck(2, secondMet, List.of("인덱스를 추가한다"))), "근거"));
    }

    @Test
    @DisplayName("답안에 있는 인용은 정답 값과 겹쳐도 점수와 인용을 그대로 둔다")
    void score_maskingDoesNotChangeScore() {
        submission = PracticeSubmission.builder().practiceProblem(problem).content("응답 시간은 13200ms다.").build();
        givenSubmissionAndCriteria();

        practiceScoringService.score(SUBMISSION_ID, List.of(
                new PracticeJudgment(FIND_ID, false, null, "근거"),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, true, List.of("3200ms")),
                        new ConditionCheck(2, false, List.of())), "근거")), "총평");

        verify(practiceScoreRepository).saveAll(scoresCaptor.capture());
        PracticeScore judgeScore = scoresCaptor.getValue().get(1);
        assertThat(judgeScore.getScore()).isEqualTo(30);
        assertThat(judgeScore.getChecks().get(0).met()).isTrue();
        assertThat(judgeScore.getChecks().get(0).evidence()).containsExactly("3200ms");
    }


    @Test
    @DisplayName("찾기 항목의 판정에 조건별 결과가 붙어 오면 0점으로 저장하지 않고 거절한다")
    void score_findWithChecks_throws() {
        givenSubmissionAndCriteria();

        assertThatThrownBy(() -> practiceScoringService.score(SUBMISSION_ID, List.of(
                new PracticeJudgment(FIND_ID, false, List.of(new ConditionCheck(1, true, List.of("3200ms"))), "근거"),
                new PracticeJudgment(JUDGE_ID, false, List.of(
                        new ConditionCheck(1, true, List.of("user_id에 인덱스를 추가한다")),
                        new ConditionCheck(2, false, List.of())), "근거")), "총평"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(practiceScoreRepository, never()).saveAll(any());
    }

}
