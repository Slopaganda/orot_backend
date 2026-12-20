package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.ContactResponse;
import com.slop.orot.domain.answerreview.dto.ContactStatus;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ContactRequestServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long COMPANY_ID = 3L;
    private static final Long PROBLEM_ID = 12L;
    private static final Long SUBMISSION_ID = 301L;
    private static final String EMAIL = "user@example.com";

    @Mock
    private AnswerReviewAccessChecker accessChecker;
    @Mock
    private SubmissionRepository submissionRepository;
    @Mock
    private ContactRequestRepository contactRequestRepository;

    @InjectMocks
    private ContactRequestService service;

    private Company company;
    private User user;
    private Submission submission;

    @BeforeEach
    void setUp() {
        company = Company.builder().companyName("오롯커머스").businessNumber("9990000101").build();
        ReflectionTestUtils.setField(company, "companyId", COMPANY_ID);
        ReflectionTestUtils.setField(company, "processStatus", CompanyStatus.APPROVED);
        Member member = Member.builder().email(EMAIL).password("pw").role(Role.USER).build();
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        user = User.builder().member(member).nickname("참여자1").build();
        submission = Submission.builder().user(user).deadlineAt(LocalDateTime.now().minusDays(1)).build();
        ReflectionTestUtils.setField(submission, "submissionId", SUBMISSION_ID);

        given(accessChecker.findCompany(MEMBER_ID)).willReturn(company);
    }

    private void givenPassedSubmission() {
        given(submissionRepository.findPassedByIdAndProblemIdForUpdate(SUBMISSION_ID, PROBLEM_ID))
                .willReturn(Optional.of(submission));
    }

    private void givenExisting(ContactRequest request) {
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionId(COMPANY_ID, SUBMISSION_ID))
                .willReturn(Optional.ofNullable(request));
    }

    private ContactRequest denied(LocalDateTime requestedAt) {
        return ContactRequest.builder().company(company).submission(submission).now(requestedAt).build();
    }

    @Test
    @DisplayName("처음 요청할 때 동의한 참여자면 이메일을 저장하고 PROVIDED")
    void firstRequestProvided() {
        givenPassedSubmission();
        givenExisting(null);
        given(contactRequestRepository.save(any(ContactRequest.class))).willAnswer(invocation -> invocation.getArgument(0));

        ContactResponse response = service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        assertThat(response.status()).isEqualTo(ContactStatus.PROVIDED);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.requestCount()).isEqualTo(1);
        verify(accessChecker).checkReviewable(company, PROBLEM_ID);
    }

    @Test
    @DisplayName("동의하지 않은 참여자면 이메일 없이 DENIED")
    void firstRequestDenied() {
        user.revokeEmailProvision();
        givenPassedSubmission();
        givenExisting(null);
        given(contactRequestRepository.save(any(ContactRequest.class))).willAnswer(invocation -> invocation.getArgument(0));

        ContactResponse response = service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        assertThat(response.status()).isEqualTo(ContactStatus.DENIED);
        assertThat(response.email()).isNull();
        assertThat(response.canRequestAgainAt()).isNotNull();
    }

    @Test
    @DisplayName("동의했어도 탈퇴·정지한 회원이면 이메일을 내주지 않는다")
    void inactiveMemberDenied() {
        ReflectionTestUtils.setField(user.getMember(), "status", MemberStatus.INACTIVE);
        givenPassedSubmission();
        givenExisting(null);
        given(contactRequestRepository.save(any(ContactRequest.class))).willAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID).status()).isEqualTo(ContactStatus.DENIED);
    }

    @Test
    @DisplayName("이미 받은 연락처에 다시 요청하면 새로 만들지 않고 처음 저장한 이메일을 돌려준다")
    void alreadyProvided() {
        ContactRequest provided = ContactRequest.builder()
                .company(company).submission(submission).providedEmail("old@example.com")
                .now(LocalDateTime.now().minusDays(1)).build();
        user.revokeEmailProvision();
        givenPassedSubmission();
        givenExisting(provided);

        ContactResponse response = service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        assertThat(response.status()).isEqualTo(ContactStatus.PROVIDED);
        assertThat(response.email()).isEqualTo("old@example.com");
        verify(contactRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("거절된 뒤 7일이 지나지 않았으면 CONTACT_REQUEST_TOO_EARLY")
    void deniedTooEarly() {
        givenPassedSubmission();
        givenExisting(denied(LocalDateTime.now().minusDays(2)));

        assertThatThrownBy(() -> service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CONTACT_REQUEST_TOO_EARLY);
    }

    @Test
    @DisplayName("거절된 뒤 7일이 지나면 동의를 다시 확인해, 그사이 동의했으면 PROVIDED로 바꾼다")
    void requestAgainProvided() {
        ContactRequest request = denied(LocalDateTime.now().minusDays(8));
        givenPassedSubmission();
        givenExisting(request);

        ContactResponse response = service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        assertThat(response.status()).isEqualTo(ContactStatus.PROVIDED);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.requestCount()).isEqualTo(2);
        verify(contactRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("재요청까지 거절됐으면 더 요청해도 기존 결과만 돌려준다")
    void deniedTwice() {
        user.revokeEmailProvision();
        ContactRequest request = denied(LocalDateTime.now().minusDays(20));
        request.requestAgain(null, LocalDateTime.now().minusDays(10));
        givenPassedSubmission();
        givenExisting(request);

        ContactResponse response = service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        assertThat(response.status()).isEqualTo(ContactStatus.DENIED);
        assertThat(response.requestCount()).isEqualTo(2);
        assertThat(response.canRequestAgainAt()).isNull();
    }

    @Test
    @DisplayName("이 문제의 통과 답안이 아니면 SUBMISSION_NOT_FOUND이고 아무것도 저장하지 않는다")
    void notPassed() {
        given(submissionRepository.findPassedByIdAndProblemIdForUpdate(SUBMISSION_ID, PROBLEM_ID))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_NOT_FOUND);
        verify(contactRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("승인되지 않은 기업이면 CONTACT_COMPANY_NOT_APPROVED이고 답안을 읽지 않는다")
    void companyNotApproved() {
        ReflectionTestUtils.setField(company, "processStatus", CompanyStatus.REJECTED);

        assertThatThrownBy(() -> service.request(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.CONTACT_COMPANY_NOT_APPROVED);
        verify(submissionRepository, never()).findPassedByIdAndProblemIdForUpdate(any(), any());
    }
}
