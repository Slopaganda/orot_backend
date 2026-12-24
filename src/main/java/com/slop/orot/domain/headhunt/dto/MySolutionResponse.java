package com.slop.orot.domain.headhunt.dto;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.headhunt.repository.SolutionRow;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 구직자가 보는 자기 풀이 한 건. hidden과 visible이 모두 false면 마감이나 평가를 기다리는 실무 풀이다.
 *
 * @param difficulty  연습 풀이에만 있다
 * @param companyName 실무 풀이에만 있다
 * @param totalScore  연습 풀이에만 있다
 * @param deadlineAt  문제 마감 시각. 실무 풀이에만 있다
 * @param passed      통과했는지. 아직 평가가 끝나지 않은 실무 풀이는 false
 * @param hidden      내가 숨겼는지
 * @param visible     지금 기업에 보이는지
 */
public record MySolutionResponse(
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

    public static MySolutionResponse from(SolutionRow row) {
        return new MySolutionResponse(row.solutionType(), row.solutionId(), row.title(), row.fieldNames(),
                row.difficulty(), row.companyName(), row.totalScore(), row.submittedAt(), row.deadlineAt(),
                row.passed(), row.hidden(), row.visible());
    }
}
