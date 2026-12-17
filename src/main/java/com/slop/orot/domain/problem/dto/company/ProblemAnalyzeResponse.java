package com.slop.orot.domain.problem.dto.company;

import java.util.List;

/**
 * 문제 분야·태그 추천 응답. 이름을 수정·게시 요청과 맞춰 그대로 다시 보낼 수 있게 한다.
 */
public record ProblemAnalyzeResponse(List<String> fieldNames, List<String> tags) {
}
