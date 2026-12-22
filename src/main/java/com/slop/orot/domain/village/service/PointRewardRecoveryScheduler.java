package com.slop.orot.domain.village.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 통과했지만 포인트를 받지 못한 풀이를 찾아 포인트를 준다.
 * 마을이 생기기 전에 통과한 풀이는 서버가 켜진 뒤 첫 실행에서, 지급에 실패한 풀이는 그다음 실행에서 받는다.
 * */
@Slf4j
@Component
@RequiredArgsConstructor
public class PointRewardRecoveryScheduler {

    private final PointRewardService pointRewardService;

    // 서버가 켜지면 바로 한 번 돌고, 그 뒤로는 정해진 간격마다 돈다.
    @Scheduled(fixedDelayString = "${village.reward.recovery.interval-minutes}", timeUnit = TimeUnit.MINUTES)
    public void run() {
        List<Long> practiceSubmissionIds = pointRewardService.findUnrewardedSubmissionIds();

        for (Long practiceSubmissionId : practiceSubmissionIds) {
            // 하나가 실패해도 나머지는 계속 준다
            try {
                pointRewardService.reward(practiceSubmissionId);
            } catch (RuntimeException e) {
                log.warn("받지 못한 포인트를 주지 못했습니다. 다음 차례에 다시 합니다. practiceSubmissionId={}",
                        practiceSubmissionId, e);
            }
        }
    }
}
