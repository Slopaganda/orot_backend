package com.slop.orot.domain.notification.controller;

import com.slop.orot.domain.notification.dto.NotificationListRequest;
import com.slop.orot.domain.notification.dto.NotificationListResponse;
import com.slop.orot.domain.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * 내 알림 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 페이지 번호·크기가 담긴 쿼리 파라미터
     * @return 200, 최신순 알림 목록·읽지 않은 알림 수·페이지 정보
     */
    @GetMapping
    public ResponseEntity<NotificationListResponse> getList(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute NotificationListRequest request) {
        return ResponseEntity.ok(notificationService.getList(memberId, request));
    }

    /**
     * 알림 읽음 API. 이미 읽은 알림이어도 204다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param notificationId 읽은 알림 ID
     * @return 204
     */
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long notificationId) {
        notificationService.markRead(memberId, notificationId);
        return ResponseEntity.noContent().build();
    }
}
