package com.slop.orot.domain.problem.dto.company;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 문제 작성 요청. 제목만 필수이고 나머지는 게시 전에 채우면 된다.
 * timeLimitMinutes가 없으면 공개 문제, 있으면 비공개 문제다.
 */
public record ProblemCreateRequest(
        @NotBlank(message = "제목은 필수 입력입니다.")
        @Size(max = 200, message = "제목은 200자 이하여야 합니다.")
        String title,

        String situation,

        @Future(message = "마감일은 현재 시각 이후여야 합니다.")
        LocalDateTime deadlineAt,

        @Positive(message = "풀이 제한 시간은 0보다 커야 합니다.")
        Integer timeLimitMinutes
) {
}
