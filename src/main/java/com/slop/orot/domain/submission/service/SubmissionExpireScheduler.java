package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.submission.repository.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class SubmissionExpireScheduler {

    private final SubmissionRepository submissionRepository;

    /**
     * 1분마다 마감 시각까지 제출하지 않은 작성 중(DRAFT) 풀이를 만료(EXPIRED)로 바꾼다.
     * 문제 자동 마감(ProblemCloseScheduler)과 따로 돈다. 제한시간이 있는 문제는 문제가 모집 중이어도 개인 마감이 먼저 지나기 때문이다.
     */
    @Transactional
    @Scheduled(fixedDelay = 60_000)
    public void expireDrafts() {
        int expired = submissionRepository.expireDrafts(LocalDateTime.now());
        if (expired > 0) {
            log.info("만료 처리한 풀이 {}건", expired);
        }
    }
}
