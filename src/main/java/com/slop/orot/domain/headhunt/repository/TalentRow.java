package com.slop.orot.domain.headhunt.repository;

import com.slop.orot.domain.headhunt.entity.OfferStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 기업에 보이는 풀이로 센 인재 한 명.
 *
 * @param averageScore 연습 풀이의 평균 점수. 연습 통과가 없으면 null
 * @param offerStatus  이 기업이 가장 최근에 보낸 제안의 상태. 보낸 적이 없으면 null
 */
public record TalentRow(
        Long userId,
        String nickname,
        List<String> fieldNames,
        int practiceCount,
        Integer averageScore,
        int submissionCount,
        LocalDateTime lastPassedAt,
        OfferStatus offerStatus
) {
}
