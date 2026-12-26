package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.ContactResponse;
import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListRequest;
import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListResponse;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.entity.FavoriteSubmission;
import com.slop.orot.domain.answerreview.repository.AnswerReviewStatsRepository;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
import com.slop.orot.domain.answerreview.repository.FavoriteSubmissionRepository;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 기업이 자기 문제의 통과 답안을 관심 풀이로 담고, 빼고, 모아 본다. 담은 사실은 참여자에게 알리지 않는다.
 * */
@Service
@RequiredArgsConstructor
public class FavoriteSubmissionService {

    private static final int DEFAULT_PAGE_SIZE = 10;

    private final AnswerReviewAccessChecker accessChecker;
    private final SubmissionRepository submissionRepository;
    private final FavoriteSubmissionRepository favoriteSubmissionRepository;
    private final ContactRequestRepository contactRequestRepository;
    private final AnswerReviewStatsRepository answerReviewStatsRepository;

    /**
     * 통과 답안을 관심 풀이로 담는다. 이미 담은 풀이를 다시 담아도 오류 없이 넘어간다.
     *
     * @param memberId     로그인한 회원 ID
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @throws BusinessException 승인되지 않은 기업일 때(FAVORITE_COMPANY_NOT_APPROVED),
     *                           내 기업의 마감 문제가 아니거나, AI 평가 중이거나, 이 문제의 통과 답안이 아닐 때(404)
     * */
    @Transactional
    public void add(Long memberId, Long problemId, Long submissionId) {
        Company company = accessChecker.findCompany(memberId);
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.FAVORITE_COMPANY_NOT_APPROVED);
        }
        accessChecker.checkReviewable(company, problemId);
        submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(
                        submissionId, problemId, SubmissionStatus.PASSED)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));

        favoriteSubmissionRepository.addIfAbsent(submissionId);
    }

    /**
     * 관심 풀이에서 뺀다. 담지 않은 풀이거나 내 기업의 풀이가 아니면 아무것도 지우지 않고 넘어간다.
     *
     * @param memberId     로그인한 회원 ID
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @throws BusinessException 기업 회원이 아닐 때
     * */
    @Transactional
    public void remove(Long memberId, Long problemId, Long submissionId) {
        Company company = accessChecker.findCompany(memberId);
        favoriteSubmissionRepository.deleteOwn(company.getCompanyId(), problemId, submissionId);
    }

    /**
     * 여러 문제에서 담은 관심 풀이를 최근에 담은 순서로 모아 본다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  페이지 번호·크기 (모두 선택)
     * @return 관심 풀이 한 페이지
     * @throws BusinessException 기업 회원이 아닐 때
     * */
    // 관심 풀이, 분야, 연락처 상태를 따로 읽으므로 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FavoriteSubmissionListResponse getList(Long memberId, FavoriteSubmissionListRequest request) {
        Company company = accessChecker.findCompany(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        Page<FavoriteSubmission> favorites =
                favoriteSubmissionRepository.findReviewable(company.getCompanyId(), PageRequest.of(page, size));
        return new FavoriteSubmissionListResponse(
                toItems(company, favorites.getContent()),
                page, size, favorites.getTotalElements(), favorites.getTotalPages());
    }

    // 분야와 연락처 상태를 한 번씩 모아 붙인다(N+1 방지).
    private List<FavoriteSubmissionListResponse.Item> toItems(Company company, List<FavoriteSubmission> favorites) {
        if (favorites.isEmpty()) {
            return List.of();
        }
        List<Long> problemIds = favorites.stream()
                .map(f -> f.getSubmission().getProblem().getProblemId()).distinct().toList();
        List<Long> submissionIds = favorites.stream().map(f -> f.getSubmission().getSubmissionId()).toList();
        Map<Long, List<String>> fieldNames = answerReviewStatsRepository.findFieldNames(problemIds);
        Map<Long, ContactRequest> contacts = contactRequestRepository
                .findByCompanyCompanyIdAndSubmissionSubmissionIdIn(company.getCompanyId(), submissionIds).stream()
                .collect(Collectors.toMap(c -> c.getSubmission().getSubmissionId(), Function.identity()));

        return favorites.stream()
                .map(f -> FavoriteSubmissionListResponse.Item.of(f,
                        fieldNames.getOrDefault(f.getSubmission().getProblem().getProblemId(), List.of()),
                        ContactResponse.statusOf(contacts.get(f.getSubmission().getSubmissionId()))))
                .toList();
    }
}
