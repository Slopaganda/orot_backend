package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.repository.TalentRow;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 인재 목록의 한 명. 이메일은 넣지 않는다.
 *
 * @param nickname     연락처를 가린 닉네임
 * @param averageScore 연습 풀이의 평균 점수. 연습 통과가 없으면 null
 * @param offerStatus  우리 기업이 가장 최근에 보낸 제안의 상태. 보낸 적이 없으면 null
 */
public record TalentResponse(
        Long userId,
        String nickname,
        List<String> fieldNames,
        int practiceCount,
        Integer averageScore,
        int submissionCount,
        LocalDateTime lastPassedAt,
        OfferStatus offerStatus
) {

    public static TalentResponse of(TalentRow row, String nickname) {
        return new TalentResponse(row.userId(), nickname, row.fieldNames(), row.practiceCount(),
                row.averageScore(), row.submissionCount(), row.lastPassedAt(), row.offerStatus());
    }
}
