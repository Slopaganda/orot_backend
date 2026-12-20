package com.slop.orot.domain.notification.dto;

import java.util.List;

// unreadCount는 이 페이지가 아니라 내 알림 전체에서 읽지 않은 개수다.
public record NotificationListResponse(
        List<NotificationResponse> items,
        long unreadCount,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
