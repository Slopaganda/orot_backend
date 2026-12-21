package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.submission.dto.SubmissionSaveRequest;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

// 풀이 화면은 SUBMISSION_DEADLINE_PASSED를 받아 시간 초과를 알린다. 만료 처리 전후로 에러 코드가 바뀌면 안 된다.
@ExtendWith(MockitoExtension.class)
class SubmissionServiceExpiredTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long USER_ID = 7L;
    private static final Long SUBMISSION_ID = 3L;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SubmissionService submissionService;

    @Test
    @DisplayName("만료된 풀이를 임시 저장하면 마감 에러를 돌려주고 내용을 바꾸지 않는다")
    void saveDraft_expired() {
        Submission submission = givenExpiredSubmission();

        assertThatThrownBy(() -> submissionService.saveDraft(MEMBER_ID, SUBMISSION_ID,
                new SubmissionSaveRequest("늦은 답안", null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        assertThat(submission.getContent()).isNull();
    }

    @Test
    @DisplayName("만료된 풀이를 취소하면 마감 에러를 돌려주고 만료 상태로 둔다")
    void cancel_expired() {
        Submission submission = givenExpiredSubmission();

        assertThatThrownBy(() -> submissionService.cancel(MEMBER_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.EXPIRED);
    }

    private Submission givenExpiredSubmission() {
        User user = User.builder().nickname("참여자").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        Submission submission = Submission.builder().user(user).deadlineAt(LocalDateTime.now().minusMinutes(5)).build();
        ReflectionTestUtils.setField(submission, "status", SubmissionStatus.EXPIRED);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        given(submissionRepository.findByIdAndUserIdForUpdate(SUBMISSION_ID, USER_ID)).willReturn(Optional.of(submission));
        return submission;
    }
}
