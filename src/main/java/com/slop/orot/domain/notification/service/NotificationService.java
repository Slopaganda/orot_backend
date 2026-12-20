package com.slop.orot.domain.notification.service;

import com.slop.orot.domain.notification.dto.NotificationListRequest;
import com.slop.orot.domain.notification.dto.NotificationListResponse;
import com.slop.orot.domain.notification.dto.NotificationResponse;
import com.slop.orot.domain.notification.entity.Notification;
import com.slop.orot.domain.notification.entity.NotificationType;
import com.slop.orot.domain.notification.repository.NotificationRepository;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    /**
     * [EVAL-004] 평가 결과 알림을 저장한다. 평가 결과를 기록하는 트랜잭션 안에서 불러, 결과와 알림이 함께 저장되게 한다.
     *
     * @param submission 평가가 끝난 풀이
     * @param passed     통과 여부
     */
    @Transactional
    public void notifyEvaluationResult(Submission submission, boolean passed) {
        notificationRepository.save(Notification.builder()
                .user(submission.getUser())
                .submission(submission)
                .type(passed ? NotificationType.EVALUATION_PASSED : NotificationType.EVALUATION_FAILED)
                .build());
    }

    /**
     * 내 알림을 최신순으로 조회한다. 페이지를 보내지 않으면 첫 페이지를 20개 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  페이지 번호·크기
     * @return 알림 목록, 읽지 않은 알림 수, 페이지 정보
     * @throws BusinessException 참여자가 아닐 때
     */
    @Transactional(readOnly = true)
    public NotificationListResponse getList(Long memberId, NotificationListRequest request) {
        Long userId = findUserId(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        Page<Notification> notifications = notificationRepository.findMine(userId, PageRequest.of(page, size));
        return new NotificationListResponse(
                notifications.getContent().stream().map(NotificationResponse::from).toList(),
                notificationRepository.countByUserUserIdAndReadAtIsNull(userId),
                page, size, notifications.getTotalElements(), notifications.getTotalPages());
    }

    /**
     * 내 알림을 읽음으로 바꾼다. 이미 읽은 알림이면 그대로 둔다.
     * 남의 알림은 403이 아니라 404로 응답해, 그 알림이 있는지도 숨긴다.
     *
     * @param memberId       로그인한 회원 ID
     * @param notificationId 읽은 알림 ID
     * @throws BusinessException 참여자가 아니거나, 본인 알림이 없을 때
     */
    @Transactional
    public void markRead(Long memberId, Long notificationId) {
        notificationRepository.findByNotificationIdAndUserUserId(notificationId, findUserId(memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND))
                .markRead(LocalDateTime.now());
    }

    private Long findUserId(Long memberId) {
        return userRepository.findByMember_MemberId(memberId)
                .map(User::getUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }
}
