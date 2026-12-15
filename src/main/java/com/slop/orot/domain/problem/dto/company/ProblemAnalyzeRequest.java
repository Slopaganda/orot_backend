package com.slop.orot.domain.problem.dto.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 문제 분야·태그 추천 요청. 입력한 글은 외부 AI로 전송되고 저장하지 않는다.
 * 상황과 요구사항의 텍스트 길이 제한은 AI 사용 비용을 막기 위한 것이다.
 */
public record ProblemAnalyzeRequest(
        @NotBlank(message = "제목은 필수 입력입니다.")
        @Size(max = 200, message = "제목은 200자 이하여야 합니다.")
        String title,

        @NotBlank(message = "상황은 필수 입력입니다.")
        @Size(max = 5000, message = "상황은 5000자 이하여야 합니다.")
        String situation,

        @NotBlank(message = "요구사항은 필수 입력입니다.")
        @Size(max = 5000, message = "요구사항은 5000자 이하여야 합니다.")
        String requirement
) {
}
