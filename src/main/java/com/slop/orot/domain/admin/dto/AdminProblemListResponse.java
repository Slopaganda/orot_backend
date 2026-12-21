package com.slop.orot.domain.admin.dto;

import java.util.List;

/**
 * 관리자의 문제 목록 응답. 페이지 번호는 1부터 시작한다.
 */
public record AdminProblemListResponse(
        List<AdminProblemResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}