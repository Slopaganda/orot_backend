package com.slop.orot.domain.headhunt.repository;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.headhunt.entity.SolutionType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 기업에 보여 줄 수 있는 풀이 한 건.
 *
 * @param difficulty  연습 풀이에만 있다
 * @param companyName 문제를 낸 기업. 실무 풀이에만 있다
 * @param totalScore  연습 풀이에만 있다
 * @param deadlineAt  문제 마감 시각. 실무 풀이에만 있다
 * @param passed      통과했는지. 실무 풀이는 평가가 끝나기 전이면 false
 * @param hidden      구직자가 숨겼는지
 * @param visible     지금 기업에 보이는지. 제안 받기를 켰는지는 따지지 않는다
 */
public record SolutionRow(
        SolutionType solutionType,
        Long solutionId,
        String title,
        List<String> fieldNames,
        Difficulty difficulty,
        String companyName,
        Integer totalScore,
        LocalDateTime submittedAt,
        LocalDateTime deadlineAt,
        boolean passed,
        boolean hidden,
        boolean visible
) {
}
