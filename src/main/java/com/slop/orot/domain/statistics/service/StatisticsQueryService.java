package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.statistics.dto.*;
import com.slop.orot.domain.statistics.entity.Competency;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryData;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryRepository;
import com.slop.orot.domain.statistics.repository.CompetencyRepository;
import com.slop.orot.domain.statistics.support.CalculatedCompetency;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.domain.statistics.support.CompetencyScale;
import com.slop.orot.domain.statistics.support.ProblemType;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatisticsQueryService {

    private final UserRepository userRepository;
    private final FieldRepository fieldRepository;
    private final CompetencyRepository competencyRepository;
    private final CompetencyHistoryRepository historyRepository;
    private final StatisticsEvaluationReader evaluationReader;
    private final CompetencyCalculator calculator;
    private final StatisticsTime time;

    // 한 응답의 여러 조회가 같은 DB 스냅샷을 읽도록 한다. 조회 중에는 역량을 생성하거나 갱신하지 않는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StatisticsResponse getCurrent(Long memberId) {
        return getCurrentByUserId(findUserId(memberId));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StatisticsHistoryResponse getHistory(Long memberId, HistoryPeriod period) {
        return getHistoryByUserId(findUserId(memberId), period);
    }

    private StatisticsResponse getCurrentByUserId(Long userId) {
        LocalDateTime now = time.now();
        List<Field> fields = readFields();
        Map<Long, Competency> current = currentByField(userId);
        var evaluations = evaluationReader.readCompleted(userId);
        Map<Long, CalculatedCompetency> counts = calculator.calculate(evaluations).stream()
                .collect(Collectors.toMap(CalculatedCompetency::fieldId, Function.identity()));

        List<FieldCompetencyResponse> responses = fields.stream().map(field -> {
            Competency competency = current.get(field.getFieldId());
            CalculatedCompetency count = counts.get(field.getFieldId());
            boolean evaluated = competency != null;
            int proficiency = evaluated ? competency.getProficiencyScore() : 0;
            return new FieldCompetencyResponse(field.getFieldId(), field.getFieldName(), evaluated,
                    CompetencyScale.displayScore(proficiency), evaluated ? competency.getInterestScore() : 0,
                    CompetencyScale.level(proficiency, evaluated),
                    count == null ? 0 : count.practiceCount(), count == null ? 0 : count.companyCount(),
                    count == null ? 0 : count.passedCount(), CompetencyScale.nextLevel(proficiency, evaluated),
                    CompetencyScale.nextLevelScore(proficiency, evaluated),
                    CompetencyScale.remainingScore(proficiency, evaluated));
        }).toList();

        Long primaryFieldId = current.values().stream()
                .sorted(Comparator.comparingInt(Competency::getProficiencyScore).reversed()
                        .thenComparing(Comparator.comparingInt(Competency::getInterestScore).reversed())
                        .thenComparing(competency -> competency.getField().getFieldId()))
                .map(competency -> competency.getField().getFieldId()).findFirst().orElse(null);
        double growth = 0;
        if (primaryFieldId != null) {
            int previous = historyRepository.findLatestByUserIdAt(userId, now.minusDays(30)).stream()
                    .filter(history -> history.fieldId().equals(primaryFieldId))
                    .mapToInt(CompetencyHistoryData::proficiencyScore).findFirst().orElse(0);
            growth = proficiencyChange(current.get(primaryFieldId).getProficiencyScore(), previous);
        }
        LocalDateTime updatedAt = current.values().stream().map(Competency::getUpdatedAt)
                .max(Comparator.naturalOrder()).orElse(null);
        int practiceCount = Math.toIntExact(evaluations.stream().filter(e -> e.type() == ProblemType.PRACTICE).count());
        int companyCount = evaluations.size() - practiceCount;
        int passedCount = Math.toIntExact(evaluations.stream().filter(e -> e.passed()).count());
        return new StatisticsResponse(now, updatedAt,
                new EvaluationCounts(evaluations.size(), practiceCount, companyCount, passedCount),
                primaryFieldId, growth, responses);
    }

    private StatisticsHistoryResponse getHistoryByUserId(Long userId, HistoryPeriod period) {
        LocalDateTime now = time.now();
        List<Field> fields = readFields();
        LocalDateTime comparisonAt = period.comparisonAt(now);
        List<LocalDateTime> sampleTimes = period.sampleTimes(now);
        LocalDateTime start = comparisonAt.isBefore(sampleTimes.getFirst()) ? comparisonAt : sampleTimes.getFirst();
        Map<Long, CompetencyHistoryData> baseline = historyRepository.findLatestByUserIdAt(userId, start).stream()
                .collect(Collectors.toMap(CompetencyHistoryData::fieldId, Function.identity()));
        List<CompetencyHistoryData> changes = historyRepository.findChangesByUserIdBetween(userId, start, now);
        Map<Long, CompetencyHistoryData> previous = stateAt(baseline, changes, comparisonAt);
        Map<Long, Competency> current = currentByField(userId);

        List<FieldComparisonResponse> comparison = fields.stream().map(field -> {
            Competency competency = current.get(field.getFieldId());
            CompetencyHistoryData old = previous.get(field.getFieldId());
            int currentProficiency = competency == null ? 0 : competency.getProficiencyScore();
            int currentInterest = competency == null ? 0 : competency.getInterestScore();
            return new FieldComparisonResponse(
                    score(field, competency != null, currentProficiency, currentInterest), historyScore(field, old),
                    proficiencyChange(currentProficiency, old == null ? 0 : old.proficiencyScore()),
                    currentInterest - (old == null ? 0 : old.interestScore()));
        }).toList();

        List<StatisticsHistoryPoint> points = new ArrayList<>();
        for (LocalDateTime sampleTime : sampleTimes) {
            Map<Long, CompetencyHistoryData> state = stateAt(baseline, changes, sampleTime);
            points.add(new StatisticsHistoryPoint(sampleTime,
                    fields.stream().map(field -> historyScore(field, state.get(field.getFieldId()))).toList()));
        }
        return new StatisticsHistoryResponse(period, now, comparisonAt, comparison, List.copyOf(points));
    }

    private Long findUserId(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED)).getUserId();
    }

    private List<Field> readFields() {
        return fieldRepository.findAll().stream().sorted(Comparator.comparing(Field::getFieldId)).toList();
    }

    private Map<Long, Competency> currentByField(Long userId) {
        return competencyRepository.findAllByUser_UserId(userId).stream()
                .collect(Collectors.toMap(competency -> competency.getField().getFieldId(), Function.identity()));
    }

    private Map<Long, CompetencyHistoryData> stateAt(Map<Long, CompetencyHistoryData> baseline,
                                                    List<CompetencyHistoryData> changes, LocalDateTime at) {
        Map<Long, CompetencyHistoryData> state = new HashMap<>(baseline);
        for (CompetencyHistoryData change : changes) {
            if (change.createdAt().isAfter(at)) {
                break;
            }
            state.put(change.fieldId(), change);
        }
        return state;
    }

    private FieldScoreResponse historyScore(Field field, CompetencyHistoryData history) {
        return score(field, history != null, history == null ? 0 : history.proficiencyScore(),
                history == null ? 0 : history.interestScore());
    }

    private FieldScoreResponse score(Field field, boolean evaluated, int proficiency, int interest) {
        return new FieldScoreResponse(field.getFieldId(), field.getFieldName(), evaluated,
                CompetencyScale.displayScore(proficiency), interest, CompetencyScale.level(proficiency, evaluated));
    }

    private double proficiencyChange(int current, int previous) {
        return (Math.min(10000, current) - Math.min(10000, previous)) / 100.0;
    }
}
