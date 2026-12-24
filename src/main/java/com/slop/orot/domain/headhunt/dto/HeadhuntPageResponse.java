package com.slop.orot.domain.headhunt.dto;

import java.util.List;

/**
 * 포지션 제안 목록의 한 페이지. 페이지 번호는 0부터 시작한다.
 */
public record HeadhuntPageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> HeadhuntPageResponse<T> of(List<T> items, int page, int size, long totalElements) {
        return new HeadhuntPageResponse<>(items, page, size, totalElements, (int) ((totalElements + size - 1) / size));
    }
}
