package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.AnswerReviewDetailResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListRequest;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSort;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSubmissionResponse;
import com.slop.orot.domain.answerreview.dto.ContactStatus;
import com.slop.orot.domain.answerreview.dto.ReviewFilter;
import com.slop.orot.domain.answerreview.dto.ReviewState;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.repository.AnswerReviewStatsRepository;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
import com.slop.orot.domain.answerreview.repository.FavoriteSubmissionRepository;
import com.slop.orot.domain.answerreview.repository.ProblemReviewStats;
import com.slop.orot.domain.answerreview.repository.ReviewTotals;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.evaluation.support.CriteriaParser;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.submission.dto.AttachmentDownload;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionFileRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.storage.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AnswerReviewQueryServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long COMPANY_ID = 3L;
    private static final Long PROBLEM_ID = 12L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 14, 0);

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private ProblemRepository problemRepository;
    @Mock
    private SubmissionRepository submissionRepository;
    @Mock
    private SubmissionFileRepository submissionFileRepository;
    @Mock
    private EvaluationRepository evaluationRepository;
    @Mock
    private ContactRequestRepository contactRequestRepository;
    @Mock
    private FavoriteSubmissionRepository favoriteSubmissionRepository;
    @Mock
    private AnswerReviewStatsRepository answerReviewStatsRepository;
    @Mock
    private FileStorage fileStorage;
    @Spy
    private CriteriaParser criteriaParser = new CriteriaParser();

    private AnswerReviewQueryService service;

    private Company company;

    @BeforeEach
    void setUp() {
        company = company(COMPANY_ID);
        AnswerReviewAccessChecker accessChecker =
                new AnswerReviewAccessChecker(companyRepository, problemRepository, answerReviewStatsRepository);
        service = new AnswerReviewQueryService(accessChecker, submissionRepository, submissionFileRepository,
                evaluationRepository, contactRequestRepository, favoriteSubmissionRepository,
                answerReviewStatsRepository, criteriaParser, fileStorage);
    }

    private static Company company(Long companyId) {
        Company company = Company.builder().companyName("오롯커머스").businessNumber("9990000101").build();
        ReflectionTestUtils.setField(company, "companyId", companyId);
        return company;
    }

    private static Problem problem(Company owner, ProblemStatus status) {
        Problem problem = Problem.builder()
                .company(owner)
                .title("재고 동기화 장애 회고")
                .situation("상황")
                .requirement("요구사항")
                .criteria("통과하려면 꼭 포함돼야 해요\n- 원인\n- 재발 방지책\n이런 내용이 있으면 탈락이에요\n- 책임 전가\n애매할 땐 이렇게 봐 주세요\n- 하나만 근거가 있어도 인정")
                .deadlineAt(NOW.minusDays(1))
                .build();
        ReflectionTestUtils.setField(problem, "problemId", PROBLEM_ID);
        ReflectionTestUtils.setField(problem, "status", status);
        return problem;
    }

    private static Submission passed(Problem problem, Long submissionId, String anonymousNo) {
        Submission submission = Submission.builder().problem(problem).deadlineAt(NOW.minusDays(1)).build();
        ReflectionTestUtils.setField(submission, "submissionId", submissionId);
        ReflectionTestUtils.setField(submission, "anonymousNo", anonymousNo);
        ReflectionTestUtils.setField(submission, "status", SubmissionStatus.PASSED);
        ReflectionTestUtils.setField(submission, "submittedAt", NOW.minusDays(3));
        ReflectionTestUtils.setField(submission, "content", "풀이 원문");
        return submission;
    }

    private static ProblemReviewStats stats(long passCount, long evaluatingCount, long contactCount) {
        return new ProblemReviewStats(PROBLEM_ID, "재고 동기화 장애 회고", "CLOSED", NOW.minusDays(1),
                passCount + evaluatingCount + 1, passCount, evaluatingCount, contactCount);
    }

    private void givenOwnClosedProblem(ProblemReviewStats stats) {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(problemRepository.findById(PROBLEM_ID)).willReturn(Optional.of(problem(company, ProblemStatus.CLOSED)));
        given(answerReviewStatsRepository.findOne(COMPANY_ID, PROBLEM_ID)).willReturn(Optional.of(stats));
    }

    @Test
    @DisplayName("기업 정보가 없으면 ACCESS_DENIED")
    void notCompany() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(MEMBER_ID, PROBLEM_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("다른 기업의 문제는 있는지 숨기려고 PROBLEM_NOT_FOUND")
    void otherCompanyProblem() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(problemRepository.findById(PROBLEM_ID)).willReturn(Optional.of(problem(company(99L), ProblemStatus.CLOSED)));

        assertThatThrownBy(() -> service.getDetail(MEMBER_ID, PROBLEM_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.PROBLEM_NOT_FOUND);
    }

    @Test
    @DisplayName("마감하지 않은 문제(OPEN, HIDDEN 등)는 PROBLEM_NOT_FOUND")
    void notClosedProblem() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(problemRepository.findById(PROBLEM_ID)).willReturn(Optional.of(problem(company, ProblemStatus.HIDDEN)));

        assertThatThrownBy(() -> service.getSubmission(MEMBER_ID, PROBLEM_ID, 301L))
                .extracting("errorCode").isEqualTo(ErrorCode.PROBLEM_NOT_FOUND);
    }

    @Test
    @DisplayName("AI 평가 중이면 통과 답안 목록을 비우고 개수도 숨긴다")
    void detailWhileEvaluating() {
        givenOwnClosedProblem(stats(2, 1, 0));

        AnswerReviewDetailResponse response = service.getDetail(MEMBER_ID, PROBLEM_ID);

        assertThat(response.problem().reviewState()).isEqualTo(ReviewState.EVALUATING);
        assertThat(response.problem().passCount()).isNull();
        assertThat(response.passedSubmissions()).isEmpty();
        verify(submissionRepository, never()).findByProblemProblemIdAndStatusOrderBySubmittedAtAsc(anyLong(), any());
    }

    @Test
    @DisplayName("검토 가능하면 통과 답안에 평가 시각, 연락처 태그, 관심 풀이 여부를 붙이고, 평가 기준을 세 덩어리로 나눈다")
    void detailReviewable() {
        givenOwnClosedProblem(stats(2, 0, 1));
        Problem problem = problem(company, ProblemStatus.CLOSED);
        Submission first = passed(problem, 301L, "AN-0001");
        Submission second = passed(problem, 302L, "AN-0002");
        Evaluation evaluation = Evaluation.builder().submission(first).build();
        ReflectionTestUtils.setField(evaluation, "evaluatedAt", NOW.minusDays(1));
        ContactRequest provided = ContactRequest.builder()
                .company(company).submission(first).providedEmail("user@example.com").now(NOW).build();

        given(answerReviewStatsRepository.findFieldNames(List.of(PROBLEM_ID)))
                .willReturn(Map.of(PROBLEM_ID, List.of("백엔드", "DevOps")));
        given(submissionRepository.findByProblemProblemIdAndStatusOrderBySubmittedAtAsc(PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(List.of(first, second));
        given(evaluationRepository.findBySubmissionSubmissionIdIn(List.of(301L, 302L))).willReturn(List.of(evaluation));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionIdIn(COMPANY_ID, List.of(301L, 302L)))
                .willReturn(List.of(provided));
        given(favoriteSubmissionRepository.findFavoriteSubmissionIds(List.of(301L, 302L))).willReturn(List.of(302L));

        AnswerReviewDetailResponse response = service.getDetail(MEMBER_ID, PROBLEM_ID);

        assertThat(response.problem().fieldNames()).containsExactly("백엔드", "DevOps");
        assertThat(response.problem().contactCount()).isEqualTo(1L);
        assertThat(response.problem().criteria().required()).isEqualTo("- 원인\n- 재발 방지책");
        assertThat(response.problem().criteria().disqualifying()).isEqualTo("- 책임 전가");
        assertThat(response.problem().criteria().guidelines()).isEqualTo("- 하나만 근거가 있어도 인정");
        assertThat(response.passedSubmissions())
                .extracting("anonymousNo", "contactStatus", "favorite")
                .containsExactly(
                        tuple("AN-0001", ContactStatus.PROVIDED, false),
                        tuple("AN-0002", ContactStatus.NONE, true));
        assertThat(response.passedSubmissions().get(0).evaluatedAt()).isEqualTo(NOW.minusDays(1));
        assertThat(response.passedSubmissions().get(1).evaluatedAt()).isNull();
    }

    @Test
    @DisplayName("이 문제의 통과 답안이 아니면(탈락·다른 문제) SUBMISSION_NOT_FOUND")
    void submissionNotPassed() {
        givenOwnClosedProblem(stats(1, 0, 0));
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(999L, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getSubmission(MEMBER_ID, PROBLEM_ID, 999L))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_NOT_FOUND);
    }

    @Test
    @DisplayName("AI 평가 중인 문제의 답안은 통과했어도 SUBMISSION_NOT_FOUND")
    void submissionWhileEvaluating() {
        givenOwnClosedProblem(stats(1, 1, 0));

        assertThatThrownBy(() -> service.getSubmission(MEMBER_ID, PROBLEM_ID, 301L))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_NOT_FOUND);
        verify(submissionRepository, never()).findBySubmissionIdAndProblemProblemIdAndStatus(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("거절된 연락처는 이메일 없이 다시 요청할 수 있는 시각만 담는다")
    void submissionDeniedContact() {
        givenOwnClosedProblem(stats(1, 0, 1));
        Submission submission = passed(problem(company, ProblemStatus.CLOSED), 301L, "AN-0001");
        ContactRequest denied = ContactRequest.builder().company(company).submission(submission).now(NOW).build();
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(301L, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.of(submission));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionId(COMPANY_ID, 301L))
                .willReturn(Optional.of(denied));
        given(submissionFileRepository.findBySubmissionSubmissionIdOrderBySubmissionFileIdAsc(301L)).willReturn(List.of());

        AnswerReviewSubmissionResponse response = service.getSubmission(MEMBER_ID, PROBLEM_ID, 301L);

        assertThat(response.content()).isEqualTo("풀이 원문");
        assertThat(response.attachments()).isEmpty();
        assertThat(response.contact().status()).isEqualTo(ContactStatus.DENIED);
        assertThat(response.contact().email()).isNull();
        assertThat(response.contact().canRequestAgainAt()).isEqualTo(NOW.plusDays(7));
    }

    @Test
    @DisplayName("첨부는 원본 파일명 대신 순번과 확장자만 내려준다")
    void attachmentNamesHidden() {
        givenOwnClosedProblem(stats(1, 0, 0));
        Submission submission = passed(problem(company, ProblemStatus.CLOSED), 301L, "AN-0001");
        SubmissionFile resume = SubmissionFile.builder().submission(submission)
                .originalName("홍길동_포트폴리오.PDF").storedPath("a").fileSize(10L).build();
        SubmissionFile noExtension = SubmissionFile.builder().submission(submission)
                .originalName("010-1234-5678").storedPath("b").fileSize(20L).build();
        ReflectionTestUtils.setField(resume, "submissionFileId", 9L);
        ReflectionTestUtils.setField(noExtension, "submissionFileId", 10L);
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(301L, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.of(submission));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionId(COMPANY_ID, 301L))
                .willReturn(Optional.empty());
        given(submissionFileRepository.findBySubmissionSubmissionIdOrderBySubmissionFileIdAsc(301L)).willReturn(List.of(resume, noExtension));

        AnswerReviewSubmissionResponse response = service.getSubmission(MEMBER_ID, PROBLEM_ID, 301L);

        assertThat(response.attachments())
                .extracting("attachmentId", "fileName", "fileSize")
                .containsExactly(tuple(9L, "첨부1.pdf", 10L), tuple(10L, "첨부2", 20L));
    }

    private void givenPassedSubmissionWithFiles() {
        givenOwnClosedProblem(stats(1, 0, 0));
        Submission submission = passed(problem(company, ProblemStatus.CLOSED), 301L, "AN-0001");
        SubmissionFile first = SubmissionFile.builder().submission(submission)
                .originalName("화면.png").storedPath("a").fileSize(10L).build();
        SubmissionFile second = SubmissionFile.builder().submission(submission)
                .originalName("홍길동_포트폴리오.PDF").storedPath("b").fileSize(20L).build();
        ReflectionTestUtils.setField(first, "submissionFileId", 9L);
        ReflectionTestUtils.setField(second, "submissionFileId", 10L);
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(301L, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.of(submission));
        given(submissionFileRepository.findBySubmissionSubmissionIdOrderBySubmissionFileIdAsc(301L))
                .willReturn(List.of(first, second));
    }

    @Test
    @DisplayName("첨부 다운로드의 파일 이름은 원본이 아니라 상세 목록과 같은 순번 이름이다")
    void downloadAttachment() {
        givenPassedSubmissionWithFiles();
        Resource resource = new ByteArrayResource(new byte[20]);
        given(fileStorage.load("b")).willReturn(resource);

        AttachmentDownload download = service.downloadAttachment(MEMBER_ID, PROBLEM_ID, 301L, 10L);

        assertThat(download.fileName()).isEqualTo("첨부2.pdf");
        assertThat(download.resource()).isSameAs(resource);
        assertThat(download.size()).isEqualTo(20L);
    }

    @Test
    @DisplayName("이 답안의 첨부가 아니면 ATTACHMENT_NOT_FOUND")
    void downloadOtherAttachment() {
        givenPassedSubmissionWithFiles();

        assertThatThrownBy(() -> service.downloadAttachment(MEMBER_ID, PROBLEM_ID, 301L, 999L))
                .extracting("errorCode").isEqualTo(ErrorCode.ATTACHMENT_NOT_FOUND);
        verify(fileStorage, never()).load(any());
    }

    @Test
    @DisplayName("다른 기업의 문제면 첨부를 읽지 않고 PROBLEM_NOT_FOUND")
    void downloadOtherCompany() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(problemRepository.findById(PROBLEM_ID)).willReturn(Optional.of(problem(company(99L), ProblemStatus.CLOSED)));

        assertThatThrownBy(() -> service.downloadAttachment(MEMBER_ID, PROBLEM_ID, 301L, 9L))
                .extracting("errorCode").isEqualTo(ErrorCode.PROBLEM_NOT_FOUND);
        verify(fileStorage, never()).load(any());
    }

    @Test
    @DisplayName("통과하지 않은 답안의 첨부는 SUBMISSION_NOT_FOUND")
    void downloadNotPassed() {
        givenOwnClosedProblem(stats(1, 0, 0));
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(999L, PROBLEM_ID, SubmissionStatus.PASSED))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.downloadAttachment(MEMBER_ID, PROBLEM_ID, 999L, 9L))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_NOT_FOUND);
        verify(fileStorage, never()).load(any());
    }

    @Test
    @DisplayName("연락처를 받은 답안은 이메일을 담고, 요청 전이면 NONE")
    void submissionContact() {
        givenOwnClosedProblem(stats(2, 0, 1));
        Problem problem = problem(company, ProblemStatus.CLOSED);
        Submission first = passed(problem, 301L, "AN-0001");
        Submission second = passed(problem, 302L, "AN-0002");
        ContactRequest provided = ContactRequest.builder()
                .company(company).submission(first).providedEmail("user@example.com").now(NOW).build();
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(eq(301L), eq(PROBLEM_ID), eq(SubmissionStatus.PASSED)))
                .willReturn(Optional.of(first));
        given(submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(eq(302L), eq(PROBLEM_ID), eq(SubmissionStatus.PASSED)))
                .willReturn(Optional.of(second));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionId(COMPANY_ID, 301L))
                .willReturn(Optional.of(provided));
        given(contactRequestRepository.findByCompanyCompanyIdAndSubmissionSubmissionId(COMPANY_ID, 302L))
                .willReturn(Optional.empty());

        assertThat(service.getSubmission(MEMBER_ID, PROBLEM_ID, 301L).contact().email()).isEqualTo("user@example.com");
        AnswerReviewSubmissionResponse none = service.getSubmission(MEMBER_ID, PROBLEM_ID, 302L);
        assertThat(none.contact().status()).isEqualTo(ContactStatus.NONE);
        assertThat(none.contact().requestCount()).isNull();
    }

    @Test
    @DisplayName("목록은 기본 필터·정렬로 조회하고, 평가 중인 문제의 통과·연락 수는 null로 숨긴다")
    void list() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(answerReviewStatsRepository.findTotals(COMPANY_ID)).willReturn(new ReviewTotals(11, 10, 1, 28, 17));
        given(answerReviewStatsRepository.findPage(COMPANY_ID, ReviewFilter.ALL, AnswerReviewSort.NEW, 10L, 10))
                .willReturn(List.of(stats(0, 2, 0), stats(6, 0, 2)));
        given(answerReviewStatsRepository.findFieldNames(any())).willReturn(Map.of());

        AnswerReviewListResponse response = service.getList(MEMBER_ID, new AnswerReviewListRequest(null, null, 1, null));

        assertThat(response.summary().passTotal()).isEqualTo(28);
        assertThat(response.counts().evaluating()).isEqualTo(1);
        assertThat(response.totalElements()).isEqualTo(11);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.items().get(0).reviewState()).isEqualTo(ReviewState.EVALUATING);
        assertThat(response.items().get(0).passCount()).isNull();
        assertThat(response.items().get(1).passCount()).isEqualTo(6L);
        assertThat(response.items().get(1).fieldNames()).isEmpty();
    }

    @Test
    @DisplayName("필터를 고르면 전체 개수도 그 필터의 개수로 센다")
    void listFiltered() {
        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(answerReviewStatsRepository.findTotals(COMPANY_ID)).willReturn(new ReviewTotals(11, 10, 1, 28, 17));
        given(answerReviewStatsRepository.findPage(COMPANY_ID, ReviewFilter.EVALUATING, AnswerReviewSort.LEFT, 0L, 10))
                .willReturn(List.of());
        given(answerReviewStatsRepository.findFieldNames(any())).willReturn(Map.of());

        AnswerReviewListResponse response = service.getList(MEMBER_ID,
                new AnswerReviewListRequest(ReviewFilter.EVALUATING, "left", null, null));

        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.totalPages()).isEqualTo(1);
    }
}
