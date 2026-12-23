package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.repository.StatisticsUserRepository;
import com.slop.orot.domain.statistics.support.StatisticsRecoveryResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

@Slf4j
@Service
public class StatisticsRecoveryService {

    private final StatisticsUserRepository userRepository;
    private final CompetencyRefreshService refreshService;
    private final int batchSize;

    public StatisticsRecoveryService(StatisticsUserRepository userRepository, CompetencyRefreshService refreshService,
                                     @Value("${statistics.recovery.batch-size:100}") int batchSize) {
        Assert.isTrue(batchSize > 0, "통계 복구 조회 크기는 1 이상이어야 합니다.");
        this.userRepository = userRepository;
        this.refreshService = refreshService;
        this.batchSize = batchSize;
    }

    // 전체 순회를 트랜잭션으로 묶지 않는다. 조회와 사용자별 갱신이 각각 연결과 잠금을 반환한다.
    public StatisticsRecoveryResult recover() {
        if (Thread.currentThread().isInterrupted()) {
            return new StatisticsRecoveryResult(0, 0, false);
        }
        long maximumUserId = userRepository.findMaximumUserId().orElse(0L);
        long afterUserId = 0;
        int attempted = 0;
        int failed = 0;

        while (afterUserId < maximumUserId) {
            if (Thread.currentThread().isInterrupted()) {
                return new StatisticsRecoveryResult(attempted, failed, false);
            }
            var userIds = userRepository.findCompletedUserIdsAfter(afterUserId, maximumUserId,
                    PageRequest.of(0, batchSize));
            if (userIds.isEmpty()) {
                break;
            }
            for (Long userId : userIds) {
                if (Thread.currentThread().isInterrupted()) {
                    return new StatisticsRecoveryResult(attempted, failed, false);
                }
                attempted++;
                try {
                    refreshService.refresh(userId);
                } catch (RuntimeException e) {
                    failed++;
                    log.warn("사용자 통계를 복구하지 못했습니다. 다음 순회에서 다시 확인합니다. userId={}", userId, e);
                }
            }
            afterUserId = userIds.getLast();
        }
        return new StatisticsRecoveryResult(attempted, failed, true);
    }
}
