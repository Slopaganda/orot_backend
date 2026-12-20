package com.slop.orot.domain.notification.dto;

import com.slop.orot.domain.notification.entity.Notification;
import com.slop.orot.domain.notification.entity.NotificationType;

import java.time.LocalDateTime;

// 참여자 본인에게만 주는 알림 한 줄. submissionId로 풀이 결과 화면을 연다.
public record NotificationResponse(
        Long notificationId,
        NotificationType type,
        Long submissionId,
        String problemTitle,
        boolean read,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getNotificationId(),
                notification.getType(),
                notification.getSubmission().getSubmissionId(),
                notification.getSubmission().getProblem().getTitle(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
