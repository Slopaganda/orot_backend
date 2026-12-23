package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.statistics.entity.Competency;
import com.slop.orot.domain.statistics.entity.CompetencyHistory;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryRepository;
import com.slop.orot.domain.statistics.repository.CompetencyRepository;
import com.slop.orot.domain.statistics.repository.StatisticsUserRepository;
import com.slop.orot.domain.statistics.support.CalculatedCompetency;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompetencyRefreshService {

    private final StatisticsUserRepository statisticsUserRepository;
    private final StatisticsEvaluationReader evaluationReader;
    private final CompetencyCalculator calculator;
    private final FieldRepository fieldRepository;
    private final CompetencyRepository competencyRepository;
    private final CompetencyHistoryRepository historyRepository;
    private final StatisticsTime time;

    /**
     * 사용자별 정상 평가를 재집계한다. 호출자는 사용자 ID만 넘기며 점수는 전달하지 않는다.
     * 사용자 잠금 이후 원본을 읽어야 뒤 요청이 앞 요청의 저장 결과를 보고 계산할 수 있다.
     * 현재 점수와 이력을 한 트랜잭션으로 저장하며, 예외는 호출자에게 전달해 전체를 롤백한다.
     * 평가 완료 이벤트와 누락 복구가 같은 진입점을 사용한다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            timeoutString = "${statistics.refresh.transaction-timeout-seconds:30}")
    public void refresh(Long userId) {
        User user = statisticsUserRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
        var calculated = calculator.calculate(evaluationReader.readCompleted(userId));
        if (calculated.isEmpty()) {
            return;
        }

        Map<Long, Field> fields = fieldRepository.findAllById(
                        calculated.stream().map(CalculatedCompetency::fieldId).toList()).stream()
                .collect(Collectors.toMap(Field::getFieldId, Function.identity()));
        if (calculated.stream().anyMatch(score -> !fields.containsKey(score.fieldId()))) {
            throw new BusinessException(ErrorCode.FIELD_NOT_FOUND);
        }
        Map<Long, Competency> existing = competencyRepository.findAllByUser_UserId(userId).stream()
                .collect(Collectors.toMap(competency -> competency.getField().getFieldId(), Function.identity()));
        LocalDateTime now = time.now();

        for (CalculatedCompetency score : calculated) {
            Competency competency = existing.get(score.fieldId());
            if (competency == null) {
                competency = competencyRepository.save(Competency.builder()
                        .user(user).field(fields.get(score.fieldId()))
                        .proficiencyScore(score.proficiencyScore()).interestScore(score.interestScore())
                        .now(now).build());
            } else {
                if (competency.getProficiencyScore() == score.proficiencyScore()
                        && competency.getInterestScore() == score.interestScore()) {
                    continue;
                }
                competency.updateScores(score.proficiencyScore(), score.interestScore(), now);
            }
            historyRepository.save(CompetencyHistory.builder()
                    .competency(competency).proficiencyScore(score.proficiencyScore())
                    .interestScore(score.interestScore()).now(now).build());
        }
    }
}
