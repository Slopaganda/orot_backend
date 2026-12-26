package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.ContactStatus;
import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListRequest;
import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListResponse;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.entity.FavoriteSubmission;
import com.slop.orot.domain.answerreview.repository.AnswerReviewStatsRepository;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
import com.slop.orot.domain.answerreview.repository.FavoriteSubmissionRepository;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class FavoriteSubmissionServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long COMPANY_ID = 3L;
    private static final Long PROBLEM_ID = 12L;
    private static final Long SUBMISSION_ID = 301L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 14, 0);

    @Mock
    private AnswerReviewAccessChecker accessChecker;
    @Mock
    private SubmissionRepository submissionRepository;
    @Mock
    private FavoriteSubmissionRepository favoriteSubmissionRepository;
    @Mock
    private ContactRequestRepository contactRequestRepository;
    @Mock
    private AnswerReviewStatsRepository answerReviewStatsRepository;

    @InjectMocks
    private FavoriteSubmissionService service;

    private Company company;

    @BeforeEach
    void setUp() {
        company = Company.builder().companyName("오롯커머스").businessNumber("9990000101").build();
        ReflectionTestUtils.setField(company, "companyId", COMPANY_ID);
        ReflectionTestUtils.setField(company, "processStatus", CompanyStatus.APPROVED);
        given(accessChecker.findCompany(MEMBER_ID)).willReturn(company);
    }

    private Submission passed(Long problemId, Long submissionId, String anonymousNo) {
        Problem problem = Problem.builder().company(company).title("문제 " + problemId).build();
        ReflectionTestUtils.setField(problem, "problemId", problemId);
        Submission submission = Submission.builder().problem(problem).deadlineAt(NOW.minusDays(1)).build();
        ReflectionTestUtils.setField(submission, "submissionId", submissionId);
        ReflectionTestUtils.setField(submission, "anonymousNo", anonymousNo);
        ReflectionTestUtils.setField(submission, "submittedAt", NOW.minusDays(3));
        return submission;
    }

    private static FavoriteSubmission favorite(Submission submission, LocalDateTime createdAt) {
        FavoriteSubmission favorite = FavoriteSubmission.builder().submission(submission).build();
        ReflectionTestUtils.setField(favorite, "createdAt", createdAt);
        return favorite;
    }

    @Test
    @DisplayName("승인된 기업이 자기 문제의 통과 답안을 담는다")
    void add() {
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(
                SUBMISSION_ID, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.of(passed(PROBLEM_ID, SUBMISSION_ID, "AN-0001")));

        service.add(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        verify(accessChecker).checkReviewable(company, PROBLEM_ID);
        verify(favoriteSubmissionRepository).addIfAbsent(SUBMISSION_ID);
    }

    @Test
    @DisplayName("승인되지 않은 기업은 담을 수 없다")
    void addNotApproved() {
        ReflectionTestUtils.setField(company, "processStatus", CompanyStatus.PENDING);

        assertThatThrownBy(() -> service.add(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FAVORITE_COMPANY_NOT_APPROVED);
        verifyNoInteractions(favoriteSubmissionRepository);
    }

    @Test
    @DisplayName("남의 문제거나 AI 평가 중인 문제의 답안은 담지 않는다")
    void addNotReviewable() {
        willThrow(new BusinessException(ErrorCode.PROBLEM_NOT_FOUND))
                .given(accessChecker).checkReviewable(company, PROBLEM_ID);

        assertThatThrownBy(() -> service.add(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.PROBLEM_NOT_FOUND);
        verify(favoriteSubmissionRepository, never()).addIfAbsent(anyLong());
    }

    @Test
    @DisplayName("이 문제의 통과 답안이 아니면 SUBMISSION_NOT_FOUND")
    void addNotPassed() {
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(
                SUBMISSION_ID, PROBLEM_ID, SubmissionStatus.PASSED)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_NOT_FOUND);
        verify(favoriteSubmissionRepository, never()).addIfAbsent(anyLong());
    }

    @Test
    @DisplayName("뺄 때는 내 기업의 풀이로 범위를 좁혀 지운다")
    void remove() {
        service.remove(MEMBER_ID, PROBLEM_ID, SUBMISSION_ID);

        verify(favoriteSubmissionRepository).deleteOwn(COMPANY_ID, PROBLEM_ID, SUBMISSION_ID);
    }

    @Test
    @DisplayName("모아 보기는 담은 순서를 지키고 문제, 분야, 연락처 상태를 붙인다")
    void list() {
        Submission first = passed(20L, 302L, "AN-0002");
        Submission second = passed(PROBLEM_ID, SUBMISSION_ID, "AN-0001");
        ContactRequest provided = ContactRequest.builder()
                .company(company).submission(second).providedEmail("user@example.com").now(NOW).build();
        given(favoriteSubmissionRepository.findReviewable(COMPANY_ID, PageRequest.of(1, 2)))
                .willReturn(new PageImpl<>(List.of(favorite(first, NOW), favorite(second, NOW.minusHours(1))),
                        PageRequest.of(1, 2), 4));
        given(answerReviewStatsRepository.findFieldNames(List.of(20L, PROBLEM_ID)))
                .willReturn(Map.of(PROBLEM_ID, List.of("백엔드")));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionIdIn(
                COMPANY_ID, List.of(302L, SUBMISSION_ID))).willReturn(List.of(provided));

        FavoriteSubmissionListResponse response =
                service.getList(MEMBER_ID, new FavoriteSubmissionListRequest(1, 2));

        assertThat(response.items())
                .extracting("problemId", "problemTitle", "fieldNames", "anonymousNo", "favoritedAt", "contactStatus")
                .containsExactly(
                        tuple(20L, "문제 20", List.of(), "AN-0002", NOW, ContactStatus.NONE),
                        tuple(PROBLEM_ID, "문제 12", List.of("백엔드"), "AN-0001", NOW.minusHours(1),
                                ContactStatus.PROVIDED));
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.totalElements()).isEqualTo(4);
        assertThat(response.totalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("담은 풀이가 없으면 분야와 연락처를 읽지 않고 빈 목록을 돌려준다")
    void emptyList() {
        given(favoriteSubmissionRepository.findReviewable(COMPANY_ID, PageRequest.of(0, 10)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        FavoriteSubmissionListResponse response =
                service.getList(MEMBER_ID, new FavoriteSubmissionListRequest(null, null));

        assertThat(response.items()).isEmpty();
        assertThat(response.size()).isEqualTo(10);
        verifyNoInteractions(contactRequestRepository, answerReviewStatsRepository);
    }
}
