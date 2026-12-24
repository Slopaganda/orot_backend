package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class HeadhuntOfferExpireScheduler {

    private final HeadhuntOfferRepository offerRepository;

    /**
     * [HEAD-010] 1분마다 답변 기한 7일이 지난 답변 대기(PENDING) 제안을 만료(EXPIRED)로 바꾼다.
     * 바꾸기 전이라도 조회와 답변에서는 이미 만료로 본다.
     */
    @Transactional
    @Scheduled(fixedDelay = 60_000)
    public void expireOffers() {
        int expired = offerRepository.expirePending(HeadhuntOffer.expireBefore(LocalDateTime.now()));
        if (expired > 0) {
            log.info("만료 처리한 포지션 제안 {}건", expired);
        }
    }
}
