package com.slop.orot.domain.notification.service;

import com.slop.orot.domain.notification.dto.NotificationListRequest;
import com.slop.orot.domain.notification.dto.NotificationListResponse;
import com.slop.orot.domain.notification.entity.Notification;
import com.slop.orot.domain.notification.entity.NotificationType;
import com.slop.orot.domain.notification.repository.NotificationRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long USER_ID = 7L;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    @DisplayName("알림 목록을 조건 없이 조회하면 첫 페이지 20개와 읽지 않은 수를 돌려준다")
    void getList_defaults() {
        givenUser();
        given(notificationRepository.findMine(USER_ID, PageRequest.of(0, 20)))
                .willReturn(new PageImpl<>(List.of(notification()), PageRequest.of(0, 20), 1));
        given(notificationRepository.countByUserUserIdAndReadAtIsNull(USER_ID)).willReturn(1L);

        NotificationListResponse response = notificationService.getList(MEMBER_ID, new NotificationListRequest(null, null));

        assertThat(response.unreadCount()).isEqualTo(1);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.items()).singleElement().satisfies(item -> {
            assertThat(item.type()).isEqualTo(NotificationType.EVALUATION_PASSED);
            assertThat(item.submissionId()).isEqualTo(3L);
            assertThat(item.problemTitle()).isEqualTo("캐시 설계");
            assertThat(item.read()).isFalse();
        });
    }

    @Test
    @DisplayName("이미 읽은 알림을 다시 읽어도 처음 읽은 시각은 바뀌지 않는다")
    void markRead_keepsFirstReadAt() {
        givenUser();
        Notification notification = notification();
        LocalDateTime first = LocalDateTime.of(2026, 12, 20, 9, 0);
        notification.markRead(first);
        given(notificationRepository.findByNotificationIdAndUserUserId(1L, USER_ID))
                .willReturn(Optional.of(notification));

        notificationService.markRead(MEMBER_ID, 1L);

        assertThat(notification.getReadAt()).isEqualTo(first);
    }

    @Test
    @DisplayName("본인 알림이 아니면 404로 거절한다")
    void markRead_notMine() {
        givenUser();
        given(notificationRepository.findByNotificationIdAndUserUserId(1L, USER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markRead(MEMBER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    @Test
    @DisplayName("참여자가 아닌 계정은 알림을 조회할 수 없다")
    void getList_notUser() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.getList(MEMBER_ID, new NotificationListRequest(null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verifyNoInteractions(notificationRepository);
    }

    private void givenUser() {
        User user = User.builder().nickname("참여자").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
    }

    private Notification notification() {
        Problem problem = Problem.builder().title("캐시 설계").build();
        Submission submission = Submission.builder().problem(problem).build();
        ReflectionTestUtils.setField(submission, "submissionId", 3L);
        return Notification.builder().submission(submission).type(NotificationType.EVALUATION_PASSED).build();
    }
}
