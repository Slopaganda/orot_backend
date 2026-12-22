package com.slop.orot.domain.village.service;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.LevelUpResponse;
import com.slop.orot.domain.village.dto.PointRewardResponse;
import com.slop.orot.domain.village.entity.PointHistory;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.repository.PointHistoryRepository;
import com.slop.orot.domain.village.repository.VillageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PointRewardServiceTest {

    private static final Long USER_ID = 3L;
    private static final Long SUBMISSION_ID = 31L;
    private static final Long HISTORY_ID = 8L;

    @Mock
    private PointHistoryRepository pointHistoryRepository;
    @Mock
    private VillageRepository villageRepository;
    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;
    @InjectMocks
    private PointRewardService pointRewardService;

    private User user;
    private PracticeProblem problem;
    private PracticeSubmission submission;
    private Village village;

    @BeforeEach
    void setUp() {
        user = User.builder().nickname("범수").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        problem = PracticeProblem.builder().difficulty(Difficulty.INTERMEDIATE).passScore(60).build();
        submission = PracticeSubmission.builder().user(user).practiceProblem(problem).content("답안").build();
        ReflectionTestUtils.setField(submission, "practiceSubmissionId", SUBMISSION_ID);
        village = Village.builder().user(user).build();
    }

    @Test
    @DisplayName("처음 통과하면 난이도에 맞는 포인트를 내역과 마을에 남기고, 마을 버전은 그대로 둔다")
    void reward() {
        grade(60);
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));
        given(villageRepository.getOrCreateForUpdate(USER_ID)).willReturn(village);

        pointRewardService.reward(SUBMISSION_ID);

        ArgumentCaptor<PointHistory> pointHistory = ArgumentCaptor.forClass(PointHistory.class);
        verify(pointHistoryRepository).save(pointHistory.capture());
        assertThat(pointHistory.getValue().getPoint()).isEqualTo(20);
        assertThat(village.getTotalPoint()).isEqualTo(20);
        assertThat(village.getBalance()).isEqualTo(20);
        assertThat(village.getVersion()).isZero();
    }

    @Test
    @DisplayName("이미 포인트를 받은 문제면 다시 주지 않는다")
    void reward_alreadyRewarded() {
        grade(90);
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));
        given(villageRepository.getOrCreateForUpdate(USER_ID)).willReturn(village);
        given(pointHistoryRepository.existsByUserAndPracticeProblem(user, problem)).willReturn(true);

        pointRewardService.reward(SUBMISSION_ID);

        verify(pointHistoryRepository, never()).save(any());
        assertThat(village.getTotalPoint()).isZero();
    }

    @Test
    @DisplayName("통과하지 못했거나 채점이 끝나지 않은 풀이에는 주지 않는다")
    void reward_notPassed() {
        given(practiceSubmissionRepository.findWithProblemById(SUBMISSION_ID)).willReturn(Optional.of(submission));
        pointRewardService.reward(SUBMISSION_ID);

        grade(59);
        pointRewardService.reward(SUBMISSION_ID);

        verifyNoInteractions(villageRepository, pointHistoryRepository);
    }

    @Test
    @DisplayName("이 포인트로 레벨이 올랐으면 새 레벨과 칭호, 땅 크기를 함께 돌려준다")
    void findReward_levelUp() {
        givenRewarded(new FieldPoint(1L, "백엔드", 70), new FieldPoint(2L, "보안", 40));

        assertThat(pointRewardService.findReward(submission))
                .isEqualTo(new PointRewardResponse(20, new LevelUpResponse(1, "백엔드 희망자", 5)));
    }

    @Test
    @DisplayName("레벨이 그대로면 받은 포인트만 돌려준다")
    void findReward_sameLevel() {
        givenRewarded(new FieldPoint(1L, "백엔드", 120));

        assertThat(pointRewardService.findReward(submission)).isEqualTo(new PointRewardResponse(20, null));
    }

    @Test
    @DisplayName("같은 문제를 다시 통과한 풀이거나 아직 지급되지 않았으면 받은 포인트가 없다")
    void findReward_none() {
        assertThat(pointRewardService.findReward(submission)).isNull();

        grade(80);
        given(pointHistoryRepository.findPassedSubmissionIds(user, problem, PageRequest.of(0, 1)))
                .willReturn(List.of(SUBMISSION_ID - 1), List.of(SUBMISSION_ID));
        assertThat(pointRewardService.findReward(submission)).isNull();
        assertThat(pointRewardService.findReward(submission)).isNull();
    }

    private void grade(int totalScore) {
        submission.completeEvaluation(totalScore, "총평", LocalDateTime.now());
    }

    private void givenRewarded(FieldPoint... fieldPoints) {
        grade(80);
        PointHistory pointHistory = PointHistory.builder().user(user).practiceProblem(problem).point(20).build();
        ReflectionTestUtils.setField(pointHistory, "pointHistoryId", HISTORY_ID);
        given(pointHistoryRepository.findPassedSubmissionIds(user, problem, PageRequest.of(0, 1)))
                .willReturn(List.of(SUBMISSION_ID));
        given(pointHistoryRepository.findByUserAndPracticeProblem(user, problem)).willReturn(Optional.of(pointHistory));
        given(pointHistoryRepository.sumByField(USER_ID, HISTORY_ID)).willReturn(List.of(fieldPoints));
    }
}
