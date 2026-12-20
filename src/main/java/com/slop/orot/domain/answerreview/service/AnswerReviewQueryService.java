package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.AnswerReviewDetailResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListRequest;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSort;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSubmissionResponse;
import com.slop.orot.domain.answerreview.dto.ContactResponse;
import com.slop.orot.domain.answerreview.dto.ReviewFilter;
import com.slop.orot.domain.answerreview.dto.ReviewState;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.repository.AnswerReviewStatsRepository;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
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
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionFileRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * [MATCH-001, 002] 기업의 답안 검토 조회. 마감(CLOSED)한 내 문제의 AI 평가 통과(PASSED) 답안만 보여 준다.
 * 남의 문제, 마감하지 않은 문제, 통과하지 않은 답안은 있는지도 숨기려고 404로 응답한다.
 * */
@Service
@RequiredArgsConstructor
public class AnswerReviewQueryService {

    private static final int DEFAULT_PAGE_SIZE = 10;

    private final CompanyRepository companyRepository;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final EvaluationRepository evaluationRepository;
    private final ContactRequestRepository contactRequestRepository;
    private final AnswerReviewStatsRepository answerReviewStatsRepository;
    private final CriteriaParser criteriaParser;

    /**
     * [MATCH-001] 답안 검토 목록
     *
     * @param memberId 로그인한 회원 ID
     * @param request  상태 필터, 정렬, 페이지 번호·크기 (모두 선택)
     * @return 요약 숫자, 필터별 개수, 문제 목록과 페이지 정보
     * @throws BusinessException 기업 회원이 아닐 때
     * */
    // 페이지, 전체 집계, 분야를 따로 읽으므로 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnswerReviewListResponse getList(Long memberId, AnswerReviewListRequest request) {
        Company company = findCompany(memberId);
        ReviewFilter filter = request.review() == null ? ReviewFilter.ALL : request.review();
        AnswerReviewSort sort = AnswerReviewSort.from(request.sort());
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        ReviewTotals totals = answerReviewStatsRepository.findTotals(company.getCompanyId());
        List<ProblemReviewStats> rows = answerReviewStatsRepository.findPage(
                company.getCompanyId(), filter, sort, (long) page * size, size);
        Map<Long, List<String>> fieldNames = answerReviewStatsRepository.findFieldNames(
                rows.stream().map(ProblemReviewStats::problemId).toList());

        List<AnswerReviewListResponse.Item> items = rows.stream()
                .map(row -> AnswerReviewListResponse.Item.from(row,
                        fieldNames.getOrDefault(row.problemId(), List.of())))
                .toList();
        long totalElements = totals.countOf(filter);
        return new AnswerReviewListResponse(
                new AnswerReviewListResponse.Summary(totals.passTotal(), totals.uncontactedTotal(), totals.evaluatingCount()),
                new AnswerReviewListResponse.Counts(totals.allCount(), totals.reviewableCount(), totals.evaluatingCount()),
                items, page, size, totalElements, (int) ((totalElements + size - 1) / size));
    }

    /**
     * [MATCH-001, 002] 답안 검토 문제 상세. AI 평가 중이면 통과 답안 목록은 비워서 돌려준다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 문제 ID
     * @return 문제 정보(개수, 문제 상황, 요구사항, 나눈 평가 기준)와 통과 답안 목록
     * @throws BusinessException 기업 회원이 아니거나, 내 기업의 마감 문제가 아닐 때(404)
     * */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnswerReviewDetailResponse getDetail(Long memberId, Long problemId) {
        Company company = findCompany(memberId);
        Problem problem = findOwnClosedProblem(company, problemId);
        ProblemReviewStats stats = findStats(company, problemId);
        List<String> fieldNames = answerReviewStatsRepository.findFieldNames(List.of(problemId))
                .getOrDefault(problemId, List.of());

        List<AnswerReviewDetailResponse.PassedSubmission> passed = stats.reviewState() == ReviewState.EVALUATING
                ? List.of()
                : findPassedSubmissions(company, problemId);
        return new AnswerReviewDetailResponse(
                AnswerReviewDetailResponse.ProblemInfo.of(problem, stats, fieldNames,
                        criteriaParser.parse(problem.getCriteria())),
                passed);
    }

    /**
     * [MATCH-002, 003] 통과 답안의 원문, AI 사용 내역, 첨부 목록, 연락처 상태
     *
     * @param memberId     로그인한 회원 ID
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 답안 원문과 첨부, 이 기업의 연락처 요청 결과
     * @throws BusinessException 내 기업의 마감 문제가 아니거나(404), 아직 AI 평가 중이거나, 이 문제의 통과 답안이 아닐 때(404)
     * */
    @Transactional(readOnly = true)
    public AnswerReviewSubmissionResponse getSubmission(Long memberId, Long problemId, Long submissionId) {
        Company company = findCompany(memberId);
        findOwnClosedProblem(company, problemId);
        // 평가가 모두 끝나기 전에는 목록에 통과 답안을 보여 주지 않으므로, 상세도 같은 기준으로 막는다.
        if (findStats(company, problemId).reviewState() == ReviewState.EVALUATING) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND);
        }
        Submission submission = submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(
                        submissionId, problemId, SubmissionStatus.PASSED)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));

        ContactResponse contact = contactRequestRepository
                .findByCompanyCompanyIdAndSubmissionSubmissionId(company.getCompanyId(), submissionId)
                .map(ContactResponse::from)
                .orElseGet(ContactResponse::none);
        return AnswerReviewSubmissionResponse.of(submission,
                submissionFileRepository.findBySubmissionSubmissionId(submissionId), contact);
    }

    // 통과 답안을 제출 순으로 읽고, 평가 시각과 연락처 상태를 한 번씩 모아 붙인다(N+1 방지).
    private List<AnswerReviewDetailResponse.PassedSubmission> findPassedSubmissions(Company company, Long problemId) {
        List<Submission> submissions = submissionRepository.findByProblemProblemIdAndStatusOrderBySubmittedAtAsc(
                problemId, SubmissionStatus.PASSED);
        if (submissions.isEmpty()) {
            return List.of();
        }
        List<Long> submissionIds = submissions.stream().map(Submission::getSubmissionId).toList();
        Map<Long, Evaluation> evaluations = evaluationRepository.findBySubmissionSubmissionIdIn(submissionIds).stream()
                .collect(Collectors.toMap(e -> e.getSubmission().getSubmissionId(), Function.identity()));
        Map<Long, ContactRequest> contacts = contactRequestRepository
                .findByCompanyCompanyIdAndSubmissionSubmissionIdIn(company.getCompanyId(), submissionIds).stream()
                .collect(Collectors.toMap(c -> c.getSubmission().getSubmissionId(), Function.identity()));

        return submissions.stream()
                .map(s -> AnswerReviewDetailResponse.PassedSubmission.of(s,
                        evaluations.get(s.getSubmissionId()),
                        ContactResponse.statusOf(contacts.get(s.getSubmissionId()))))
                .toList();
    }

    private Company findCompany(Long memberId) {
        return companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }

    // 남의 문제와 마감하지 않은 문제는 있는지도 숨기려고 404로 응답한다.
    private Problem findOwnClosedProblem(Company company, Long problemId) {
        return problemRepository.findById(problemId)
                .filter(problem -> problem.getCompany().getCompanyId().equals(company.getCompanyId()))
                .filter(problem -> problem.getStatus() == ProblemStatus.CLOSED)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));
    }

    private ProblemReviewStats findStats(Company company, Long problemId) {
        return answerReviewStatsRepository.findOne(company.getCompanyId(), problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));
    }
}
