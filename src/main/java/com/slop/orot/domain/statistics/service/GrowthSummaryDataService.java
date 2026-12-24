package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.dto.*;
import com.slop.orot.domain.statistics.entity.GrowthSummary;
import com.slop.orot.domain.statistics.repository.*;
import com.slop.orot.domain.statistics.support.GrowthSummaryPolicy;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class GrowthSummaryDataService {

    private final UserRepository users;
    private final GrowthSummaryRepository summaries;
    private final StatisticsQueryService statistics;
    private final StatisticsEvaluationRepository evaluations;
    private final GrowthSummaryLock lock;
    private final StatisticsTime time;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 30)
    public GrowthSummaryResponse get(Long memberId) {
        User user = findUser(memberId);
        int count = statistics.getCurrent(memberId).evaluationCounts().evaluatedCount();
        return GrowthSummaryPolicy.status(summaries.findByUser_UserId(user.getUserId()).orElse(null), count, time.now());
    }

    // 건수, 점수, 변화, 최근 피드백을 하나의 DB 스냅샷에서 읽고 LLM 호출 전에 연결을 반환한다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 30)
    public Input prepare(Long memberId) {
        User user = findUser(memberId);
        var current = statistics.getCurrent(memberId);
        var saved = summaries.findByUser_UserId(user.getUserId()).orElse(null);
        requireReady(GrowthSummaryPolicy.status(saved, current.evaluationCounts().evaluatedCount(), time.now()));
        var page = PageRequest.of(0, 10);
        var recent = Stream.concat(evaluations.findRecentPracticeFeedback(user.getUserId(), page).stream(),
                        evaluations.findRecentCompanyFeedback(user.getUserId(), page).stream())
                .sorted(Comparator.comparing(GrowthFeedbackData::evaluatedAt).reversed()
                        .thenComparing(GrowthFeedbackData::evaluationId, Comparator.reverseOrder())
                        .thenComparing(f -> f.score() == null ? 1 : 0))
                .limit(10).toList();
        return new Input(current, statistics.getHistory(memberId, HistoryPeriod.MONTH), recent);
    }

    @Transactional(timeout = 30)
    public GrowthSummaryResponse save(Long memberId, String token, int evaluatedCount, String text) {
        // 저장할 때만 짧게 잠근다. 진입 시 예약을 갱신하고, 최종 일일 제한은 DB 잠금 안에서 재검사한다.
        User user = users.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        if (!lock.renewForSave(memberId, token)) {
            throw new BusinessException(ErrorCode.GROWTH_SUMMARY_IN_PROGRESS);
        }
        GrowthSummary saved = summaries.findByUser_UserId(user.getUserId()).orElse(null);
        var now = time.now();
        requireReady(GrowthSummaryPolicy.status(saved, evaluatedCount, now));
        if (saved == null) {
            saved = summaries.save(GrowthSummary.builder().user(user).summary(text).evaluatedCount(evaluatedCount).now(now).build());
        } else {
            saved.updateSummary(text, evaluatedCount, now);
        }
        summaries.flush();
        return GrowthSummaryPolicy.status(saved, evaluatedCount, now);
    }

    private User findUser(Long memberId) {
        if (memberId == null) { throw new BusinessException(ErrorCode.UNAUTHORIZED); }
        return users.findByMember_MemberId(memberId).orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }

    private void requireReady(GrowthSummaryResponse status) {
        if (!status.canGenerate()) {
            throw new BusinessException("DAILY_LIMIT".equals(status.unavailableReason())
                    ? ErrorCode.GROWTH_SUMMARY_DAILY_LIMIT : ErrorCode.GROWTH_SUMMARY_NOT_READY);
        }
    }

    public record Input(StatisticsResponse current, StatisticsHistoryResponse history, List<GrowthFeedbackData> recent) { }
}
