package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProblemCloseScheduler {

    private final ProblemRepository problemRepository;

    /**
     * 1분마다 마감 시각이 지난 모집 중(OPEN) 문제를 마감(CLOSED)으로 바꾼다.
     */
    @Transactional
    @Scheduled(fixedDelay = 60_000)
    public void closeExpiredProblems() {
        // 마감 시각이 지난 모집 중 문제를 잠그고 조회한다
        List<Problem> expired =
                problemRepository.findExpiredForUpdate(ProblemStatus.OPEN, LocalDateTime.now());

        // 찾은 문제를 하나씩 마감한다.
        expired.forEach(Problem::close);

        // 마감한 것이 있을 때만 기록한다
        if (!expired.isEmpty()) {
            log.info("마감한 문제 {}건", expired.size());
        }
    }
}
