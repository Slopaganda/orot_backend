package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.Verdict;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 기업이 보는 인재의 풀이 한 건. 첨부 파일과 AI 활용 내역은 넣지 않는다.
 *
 * @param difficulty  연습 풀이에만 있다
 * @param companyName 실무 풀이에만 있다
 * @param content     이메일, 전화번호, 메신저와 SNS 주소를 가린 답안
 * @param evaluation  채점 결과. 실무 풀이는 null
 */
public record TalentSolutionResponse(
        SolutionType solutionType,
        Long solutionId,
        String title,
        List<String> fieldNames,
        Difficulty difficulty,
        String companyName,
        String situation,
        String requirement,
        String content,
        LocalDateTime submittedAt,
        Evaluation evaluation
) {

    public record Evaluation(
            Integer totalScore,
            Integer passScore,
            String summary,
            List<Item> items
    ) {
    }

    public record Item(
            String item,
            Integer maxScore,
            Integer score,
            Verdict verdict,
            String reason
    ) {
    }
}
