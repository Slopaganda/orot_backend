package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeHiddenValueMasker;
import com.slop.orot.domain.practice.support.PracticeScoreCalculator;
import com.slop.orot.domain.statistics.event.PracticeEvaluationCompletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PracticeScoringService {

    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;
    private final PracticeScoreRepository practiceScoreRepository;
    private final PracticeScoreCalculator practiceScoreCalculator;
    private final PracticeHiddenValueMasker practiceHiddenValueMasker;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 연습 풀이의 채점 결과를 계산해 저장한다.
     * LLM의 판정을 받아 항목별 점수와 총점, 통과 여부를 코드로 계산한다.
     * 판정 근거·조건별 인용·총평에서 참여자가 적지 않은 찾기 항목의 정답 값은 가리고 저장한다.
     * 항목별 채점 결과와 풀이의 채점 결과는 한 트랜잭션으로 저장한다.
     * 풀이를 잠그고 시작하므로 같은 풀이의 실패 기록과 겹쳐도 한쪽씩 차례로 처리된다.
     *
     * @param practiceSubmissionId 채점할 풀이 ID
     * @param practiceJudgments 평가 항목마다 하나씩 있는 LLM의 판정
     * @param summary LLM이 쓴 총평
     * @throws IllegalArgumentException 풀이가 없거나, 판정이 평가 항목과 맞지 않거나, 총평이 없을 때
     * @throws IllegalStateException 이미 채점이 끝난 풀이일 때
     *
     */
    @Transactional
    public void score(Long practiceSubmissionId, List<PracticeJudgment> practiceJudgments, String summary) {

        // 1. 채점할 풀이를 잠그고 찾기
        PracticeSubmission practiceSubmission = practiceSubmissionRepository.findByIdForUpdate(practiceSubmissionId)
                .orElseThrow(() -> new IllegalArgumentException("채점할 풀이를 찾을 수 없습니다."));

        if (summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("총평이 없습니다.");
        }

        // 2. 문제의 평가 항목과 LLM의 판정이 하나씩 짝이 맞는지 확인
        List<PracticeCriteria> practiceCriteriaList = practiceCriteriaRepository
                .findByPracticeProblemOrderByPracticeCriteriaIdAsc(practiceSubmission.getPracticeProblem());

        Map<Long, PracticeJudgment> judgmentByCriteriaId = practiceJudgments.stream()
                .collect(Collectors.toMap(PracticeJudgment::practiceCriteriaId, Function.identity(), (a, b) -> a));

        if (practiceJudgments.size() != practiceCriteriaList.size()
                || practiceCriteriaList.stream()
                .anyMatch(practiceCriteria -> !judgmentByCriteriaId.containsKey(practiceCriteria.getPracticeCriteriaId()))) {
            throw new IllegalArgumentException("판정이 평가 항목과 맞지 않습니다.");
        }

        // 참여자에게 보이는 글에 비공개 정답 값이 새지 않게 가린다.
        String content = practiceSubmission.getContent();
        Map<Long, PracticeJudgment> maskedJudgmentByCriteriaId = practiceHiddenValueMasker
                .maskJudgments(practiceCriteriaList.stream()
                        .map(practiceCriteria -> judgmentByCriteriaId.get(practiceCriteria.getPracticeCriteriaId()))
                        .toList(), practiceCriteriaList, content)
                .stream()
                .collect(Collectors.toMap(PracticeJudgment::practiceCriteriaId, Function.identity()));
        String maskedSummary = practiceHiddenValueMasker.maskSummary(summary, practiceCriteriaList, content);

        // 3. 항목별 점수 계산
        List<PracticeScore> practiceScores = new ArrayList<>();
        int totalScore = 0;

        for (PracticeCriteria practiceCriteria : practiceCriteriaList) {
            // 점수는 LLM이 낸 인용 그대로 답안과 대조하고, 저장하는 근거와 인용에만 가린 글을 쓴다.
            PracticeScore practiceScore = practiceScoreCalculator.calculate(
                    practiceSubmission, practiceCriteria,
                    judgmentByCriteriaId.get(practiceCriteria.getPracticeCriteriaId()),
                    maskedJudgmentByCriteriaId.get(practiceCriteria.getPracticeCriteriaId()));

            practiceScores.add(practiceScore);
            totalScore += practiceScore.getScore();
        }

        // 4. 총점과 통과 여부를 풀이에 기록하고 항목별 결과 저장
        practiceSubmission.completeEvaluation(totalScore, maskedSummary, LocalDateTime.now());

        practiceScoreRepository.saveAll(practiceScores);
        eventPublisher.publishEvent(new PracticeEvaluationCompletedEvent(practiceSubmissionId));
    }

    /**
     * 연습 풀이를 채점 실패로 기록한다.
     * 답안은 그대로 남으므로 나중에 같은 답안을 다시 채점할 수 있다.
     * 풀이를 잠그고 최신 상태를 확인하므로, 그사이 채점이 끝난 풀이를 실패로 덮어쓰지 않는다.
     *
     * @param practiceSubmissionId 채점에 실패한 풀이 ID
     * @throws IllegalArgumentException 풀이가 없을 때
     * @throws IllegalStateException 이미 채점이 끝난 풀이일 때
     *
     */
    @Transactional
    public void fail(Long practiceSubmissionId) {
        PracticeSubmission practiceSubmission = practiceSubmissionRepository.findByIdForUpdate(practiceSubmissionId)
                .orElseThrow(() -> new IllegalArgumentException("채점할 풀이를 찾을 수 없습니다."));

        practiceSubmission.failEvaluation();
    }
}
