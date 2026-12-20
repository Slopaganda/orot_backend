package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.notification.entity.Notification;
import com.slop.orot.domain.notification.entity.NotificationType;
import com.slop.orot.domain.notification.repository.NotificationRepository;
import com.slop.orot.domain.notification.service.NotificationService;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class EvaluationWriterTest {

    private static final Long EVALUATION_ID = 1L;

    @Mock
    private EvaluationRepository evaluationRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    private EvaluationWriter evaluationWriter;
    private User user;
    private Submission submission;
    private Evaluation evaluation;

    @BeforeEach
    void setUp() {
        evaluationWriter = new EvaluationWriter(evaluationRepository,
                new NotificationService(notificationRepository, userRepository), JsonMapper.builder().build());
        user = User.builder().nickname("참여자").build();
        submission = Submission.builder().user(user).deadlineAt(LocalDateTime.now()).build();
        ReflectionTestUtils.setField(submission, "status", SubmissionStatus.EVALUATING);
        evaluation = Evaluation.builder().submission(submission).build();
        given(evaluationRepository.findByIdForUpdate(EVALUATION_ID)).willReturn(Optional.of(evaluation));
    }

    @Test
    @DisplayName("합격하면 풀이를 PASSED로 바꾸고 참여자에게 통과 알림을 남긴다")
    void complete_passed() {
        evaluationWriter.complete(EVALUATION_ID, true, "요약", "피드백", null, "model");

        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.PASSED);
        assertSavedNotification(NotificationType.EVALUATION_PASSED);
    }

    @Test
    @DisplayName("기준에 못 미치면 풀이를 FAILED로 바꾸고 미통과 알림을 남긴다")
    void complete_failed() {
        evaluationWriter.complete(EVALUATION_ID, false, "요약", "피드백", null, "model");

        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertSavedNotification(NotificationType.EVALUATION_FAILED);
    }

    @Test
    @DisplayName("1차 검토에서 걸린 답안도 미통과 알림을 남긴다")
    void invalidate() {
        evaluationWriter.invalidate(EVALUATION_ID, "피드백", null, "model");

        assertSavedNotification(NotificationType.EVALUATION_FAILED);
    }

    @Test
    @DisplayName("평가 오류는 기준 미달이 아니므로 알림을 남기지 않는다")
    void recordFailure_noNotification() {
        evaluationWriter.recordFailure(EVALUATION_ID, 1);

        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.EVALUATING);
        verifyNoInteractions(notificationRepository);
    }

    @Test
    @DisplayName("이미 끝난 평가를 다시 완료해도 알림을 또 남기지 않는다")
    void complete_alreadyDone_noNotification() {
        evaluation.complete(true, "요약", "피드백", null, "model", LocalDateTime.now());

        evaluationWriter.complete(EVALUATION_ID, true, "요약", "피드백", null, "model");

        verifyNoInteractions(notificationRepository);
    }

    private void assertSavedNotification(NotificationType type) {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(type);
        assertThat(captor.getValue().getUser()).isSameAs(user);
        assertThat(captor.getValue().getSubmission()).isSameAs(submission);
    }
}
