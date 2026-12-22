package com.slop.orot.domain.village.service;

import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.LevelUpResponse;
import com.slop.orot.domain.village.dto.PointRewardResponse;
import com.slop.orot.domain.village.entity.PointHistory;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageLevel;
import com.slop.orot.domain.village.repository.PointHistoryRepository;
import com.slop.orot.domain.village.repository.VillageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PointRewardService {

    private final PointHistoryRepository pointHistoryRepository;
    private final VillageRepository villageRepository;
    private final PracticeSubmissionRepository practiceSubmissionRepository;

    /**
     * [GAME-001, 002] 통과한 풀이에 난이도별 포인트를 준다.
     * 통과하지 못했거나 같은 문제로 이미 받았으면 아무것도 하지 않으므로, 여러 번 불러도 한 번만 준다.
     *
     * @param practiceSubmissionId 채점이 끝난 풀이 ID
     */
    @Transactional
    public void reward(Long practiceSubmissionId) {
        PracticeSubmission practiceSubmission = practiceSubmissionRepository.findWithProblemById(practiceSubmissionId)
                .orElseThrow(() -> new IllegalArgumentException("포인트를 줄 풀이를 찾을 수 없습니다."));

        if (!Boolean.TRUE.equals(practiceSubmission.getPassed())) {
            return;
        }

        // 마을을 먼저 잠근다. 같은 문제의 풀이 두 개가 동시에 통과해도 뒤 요청이 앞 요청의 지급 내역을 보고 멈춘다
        User user = practiceSubmission.getUser();
        PracticeProblem practiceProblem = practiceSubmission.getPracticeProblem();
        Village village = villageRepository.getOrCreateForUpdate(user.getUserId());

        if (pointHistoryRepository.existsByUserAndPracticeProblem(user, practiceProblem)) {
            return;
        }

        // 내역을 남기고 마을에 포인트를 더한다
        int point = practiceProblem.getDifficulty().getPoint();
        pointHistoryRepository.save(PointHistory.builder()
                .user(user)
                .practiceProblem(practiceProblem)
                .point(point)
                .build());
        village.earn(point);
    }

    /**
     * 통과했지만 아직 포인트를 받지 못한 풀이를 찾는다.
     *
     * @return 풀이 ID 목록, 없으면 빈 목록
     */
    @Transactional(readOnly = true)
    public List<Long> findUnrewardedSubmissionIds() {
        return pointHistoryRepository.findUnrewardedSubmissionIds();
    }

    /**
     * [GAME-014] 이 풀이로 받은 포인트를 찾는다.
     * 레벨이 올랐는지는 이 포인트를 받기 전과 받은 뒤의 합을 비교해 정한다.
     *
     * @param practiceSubmission 채점이 끝난 풀이
     * @return 받은 포인트와 오른 레벨, 이 풀이로 받은 포인트가 없으면 null
     */
    @Transactional(readOnly = true)
    public PointRewardResponse findReward(PracticeSubmission practiceSubmission) {
        if (!Boolean.TRUE.equals(practiceSubmission.getPassed())) {
            return null;
        }

        // 같은 문제를 다시 통과한 풀이면 받은 포인트가 없다
        User user = practiceSubmission.getUser();
        PracticeProblem practiceProblem = practiceSubmission.getPracticeProblem();
        List<Long> firstPassedIds = pointHistoryRepository
                .findPassedSubmissionIds(user, practiceProblem, PageRequest.of(0, 1));
        if (!firstPassedIds.contains(practiceSubmission.getPracticeSubmissionId())) {
            return null;
        }

        return pointHistoryRepository.findByUserAndPracticeProblem(user, practiceProblem)
                .map(pointHistory -> new PointRewardResponse(
                        pointHistory.getPoint(),
                        findLevelUp(user.getUserId(), pointHistory)))
                .orElse(null);
    }

    private LevelUpResponse findLevelUp(Long userId, PointHistory pointHistory) {
        List<FieldPoint> fieldPoints = pointHistoryRepository.sumByField(userId, pointHistory.getPointHistoryId());
        int after = (int) fieldPoints.stream().mapToLong(FieldPoint::point).sum();

        VillageLevel levelBefore = VillageLevel.of(after - pointHistory.getPoint());
        VillageLevel levelAfter = VillageLevel.of(after);
        if (levelBefore == levelAfter) {
            return null;
        }

        return new LevelUpResponse(
                levelAfter.getNumber(),
                levelAfter.titleOf(fieldPoints.getFirst().fieldName()),
                levelAfter.getLandSize());
    }
}
