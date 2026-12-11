package com.slop.orot.domain.user.dto;

import java.util.List;

/**
 * [USER-003] 문제 풀이 내역 응답. 실무 풀이와 연습 풀이를 한 목록에 최신순으로 섞어 담는다.
 * */
public record SolutionHistoryResponse(
        List<SolutionHistoryItemResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
