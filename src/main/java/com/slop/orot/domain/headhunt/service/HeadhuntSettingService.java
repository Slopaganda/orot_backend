package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.headhunt.dto.HeadhuntPageResponse;
import com.slop.orot.domain.headhunt.dto.HeadhuntSettingResponse;
import com.slop.orot.domain.headhunt.dto.MySolutionListRequest;
import com.slop.orot.domain.headhunt.dto.MySolutionResponse;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.headhunt.repository.HeadhuntHiddenSolutionRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository.OfferStatusCount;
import com.slop.orot.domain.headhunt.repository.HeadhuntSolutionRepository;
import com.slop.orot.domain.headhunt.repository.SolutionRow;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class HeadhuntSettingService {

    private static final int DEFAULT_PAGE_SIZE = 10;

    // 숨길 수 있는 실무 풀이의 상태. 마감이나 평가를 기다리는 풀이도 미리 숨길 수 있다
    private static final Set<SubmissionStatus> HIDEABLE_STATUSES =
            EnumSet.of(SubmissionStatus.SUBMITTED, SubmissionStatus.EVALUATING, SubmissionStatus.PASSED);
    private static final Set<ProblemStatus> HIDEABLE_PROBLEM_STATUSES =
            EnumSet.of(ProblemStatus.OPEN, ProblemStatus.CLOSED);

    private final HeadhuntAccessChecker accessChecker;
    private final HeadhuntSolutionRepository solutionRepository;
    private final HeadhuntHiddenSolutionRepository hiddenSolutionRepository;
    private final HeadhuntOfferRepository offerRepository;
    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final SubmissionRepository submissionRepository;

    /**
     * [HEAD-001] 내 포지션 제안 설정을 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 켰는지 여부, 닉네임, 보이는 풀이와 숨긴 풀이 수, 답변 대기 제안 수
     * @throws BusinessException 구직자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional(readOnly = true)
    public HeadhuntSettingResponse getSetting(Long memberId) {
        return toResponse(accessChecker.findActiveUser(memberId));
    }

    /**
     * [HEAD-001] 포지션 제안 받기를 켜거나 끈다.
     * 끄면 기업의 인재 목록, 상세, 추천에서 바로 빠진다. 이미 받은 제안은 남아 있고 계속 답할 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param isOpen true면 켜고 false면 끈다
     * @return 바뀐 설정
     * @throws BusinessException 구직자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional
    public HeadhuntSettingResponse changeSetting(Long memberId, boolean isOpen) {
        User user = accessChecker.findActiveUser(memberId);
        user.changeHeadhuntOpen(isOpen);

        return toResponse(user);
    }

    /**
     * [HEAD-007] 기업에 보여 줄 내 풀이를 최근에 낸 것부터 한 페이지 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 풀이 종류, 페이지 번호와 크기, 비어 있으면 전체 0쪽 10개
     * @return 풀이마다 숨겼는지, 지금 기업에 보이는지가 담긴 목록
     * @throws BusinessException 구직자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional(readOnly = true)
    public HeadhuntPageResponse<MySolutionResponse> getSolutions(Long memberId, MySolutionListRequest request) {
        User user = accessChecker.findActiveUser(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        // 한 사람의 풀이라 수가 많지 않다. 모두 읽어 종류로 거른 뒤 한 페이지만 자른다
        List<SolutionRow> solutions = solutionRepository.findMine(user.getUserId()).stream()
                .filter(row -> request.solutionType() == null || row.solutionType() == request.solutionType())
                .toList();

        return HeadhuntPageResponse.of(
                solutions.stream().skip((long) page * size).limit(size).map(MySolutionResponse::from).toList(),
                page, size, solutions.size());
    }

    /**
     * [HEAD-007] 풀이를 기업에 숨긴다. 이미 숨긴 풀이여도 오류가 아니다.
     * 같은 문제에 낸 다른 풀이도 함께 보이지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @throws BusinessException 남의 풀이거나(ACCESS_DENIED), 없거나 기업에 보여 줄 수 없는 풀이일 때(404)
     */
    @Transactional
    public void hide(Long memberId, SolutionType solutionType, Long solutionId) {
        Long userId = accessChecker.findActiveUser(memberId).getUserId();

        switch (solutionType) {
            case PRACTICE -> {
                findMyPractice(userId, solutionId);
                hiddenSolutionRepository.hidePractice(userId, solutionId);
            }
            case SUBMISSION -> {
                findMySubmission(userId, solutionId);
                hiddenSolutionRepository.hideSubmission(userId, solutionId);
            }
        }
    }

    /**
     * [HEAD-007] 숨긴 풀이를 다시 보이게 한다. 숨기지 않은 풀이여도 오류가 아니다.
     *
     * @param memberId 로그인한 회원 ID
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @throws BusinessException 남의 풀이거나(ACCESS_DENIED), 없거나 기업에 보여 줄 수 없는 풀이일 때(404)
     */
    @Transactional
    public void show(Long memberId, SolutionType solutionType, Long solutionId) {
        Long userId = accessChecker.findActiveUser(memberId).getUserId();

        switch (solutionType) {
            case PRACTICE -> hiddenSolutionRepository.showPractice(userId,
                    findMyPractice(userId, solutionId).getPracticeProblem().getPracticeProblemId());
            case SUBMISSION -> hiddenSolutionRepository.showSubmission(userId,
                    findMySubmission(userId, solutionId).getProblem().getProblemId());
        }
    }

    private HeadhuntSettingResponse toResponse(User user) {
        List<SolutionRow> solutions = solutionRepository.findMine(user.getUserId());
        long pendingOfferCount = offerRepository
                .countByStatus(user.getUserId(), HeadhuntOffer.expireBefore(LocalDateTime.now())).stream()
                .filter(count -> count.getStatus() == OfferStatus.PENDING)
                .mapToLong(OfferStatusCount::getCount)
                .sum();

        return new HeadhuntSettingResponse(
                user.isHeadhuntOpen(),
                user.getNickname(),
                (int) solutions.stream().filter(SolutionRow::visible).count(),
                (int) solutions.stream().filter(SolutionRow::hidden).count(),
                pendingOfferCount);
    }

    // 내가 통과한 연습 풀이를 찾는다.
    private PracticeSubmission findMyPractice(Long userId, Long practiceSubmissionId) {
        PracticeSubmission submission = practiceSubmissionRepository.findWithProblemById(practiceSubmissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND));

        if (!submission.getUser().getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (submission.getStatus() != PracticeSubmissionStatus.DONE || !submission.getPassed()) {
            throw new BusinessException(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND);
        }

        return submission;
    }

    // 공개 문제에 낸 내 실무 풀이를 찾는다. HeadhuntSolutionRepository가 목록에 넣는 조건과 같다.
    private Submission findMySubmission(Long userId, Long submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));

        if (!submission.getUser().getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        Problem problem = submission.getProblem();
        if (problem.getTimeLimitMinutes() != null
                || !HIDEABLE_PROBLEM_STATUSES.contains(problem.getStatus())
                || !HIDEABLE_STATUSES.contains(submission.getStatus())) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND);
        }

        return submission;
    }
}
