package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeConditionCheckResponse;
import com.slop.orot.domain.practice.dto.PracticeEvaluationResponse;
import com.slop.orot.domain.practice.dto.PracticeModelAnswerItemResponse;
import com.slop.orot.domain.practice.dto.PracticeModelAnswerResponse;
import com.slop.orot.domain.practice.dto.PracticeRegradeResponse;
import com.slop.orot.domain.practice.dto.PracticeScoreResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionDetailResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionSummaryResponse;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.practice.event.PracticeGradingRequestedEvent;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeFeedbackFilter;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.service.PointRewardService;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PracticeSubmissionService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final PracticeProblemRepository practiceProblemRepository;
    private final PracticeScoreRepository practiceScoreRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;
    private final UserRepository userRepository;
    private final PracticeProblemService practiceProblemService;
    private final PointRewardService pointRewardService;
    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * 연습 문제 풀이 제출을 처리한다.
     * 참여자와 문제를 확인한 뒤 평가 중(EVALUATING) 상태로 저장한다.
     * 채점은 저장이 끝난 뒤에 따로 시작되므로, 이 요청은 채점을 기다리지 않고 응답한다.
     * 답안은 문제 난이도에 정해진 최대 글자 수까지만 받는다.
     * 같은 문제를 다시 풀어도 이전 풀이를 고치지 않고 새 제출 건을 만든다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceProblemId 푼 연습 문제 ID
     * @param practiceSubmissionCreateRequest 답안이 담긴 제출 요청
     * @return 저장된 제출 건의 ID와 상태가 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 문제가 없거나 공개 상태가 아니거나, 답안이 너무 길 때
     *
     */
    @Transactional
    public PracticeSubmissionCreateResponse submit(Long memberId, Long practiceProblemId,
                                                   PracticeSubmissionCreateRequest practiceSubmissionCreateRequest) {
        // 기업·관리자 계정은 tbl_user에 행이 없으므로 참여자가 아니면 여기서 걸러진다.
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        PracticeProblem practiceProblem = practiceProblemRepository.findPublishedById(practiceProblemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND));

        if (practiceSubmissionCreateRequest.content().length() > practiceProblem.getDifficulty().getMaxAnswerLength()) {
            throw new BusinessException(ErrorCode.PRACTICE_ANSWER_TOO_LONG);
        }

        PracticeSubmission practiceSubmission = PracticeSubmission.builder()
                .practiceProblem(practiceProblem)
                .user(user)
                .content(practiceSubmissionCreateRequest.content())
                .build();
        practiceSubmissionRepository.save(practiceSubmission);

        // 이 트랜잭션이 커밋된 뒤에 채점이 시작된다.
        applicationEventPublisher.publishEvent(new PracticeGradingRequestedEvent(practiceSubmission.getPracticeSubmissionId()));

        return new PracticeSubmissionCreateResponse(
                practiceSubmission.getPracticeSubmissionId(), practiceSubmission.getStatus());
    }

    /**
     * 채점에 실패한 풀이의 다시 채점 요청을 처리한다.
     * 답안은 그대로 두고 상태만 평가 중(EVALUATING)으로 되돌린 뒤, 제출 때와 같은 방법으로 채점을 시작한다.
     * 같은 풀이에 요청이 겹쳐도 채점이 한 번만 시작되도록 풀이를 잠그고 읽는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceSubmissionId 다시 채점할 풀이 ID
     * @return 풀이 ID와 상태(EVALUATING)가 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 풀이가 없거나, 본인의 풀이가 아니거나, 채점에 실패한 풀이가 아닐 때
     *
     */
    @Transactional
    public PracticeRegradeResponse regrade(Long memberId, Long practiceSubmissionId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        PracticeSubmission practiceSubmission = practiceSubmissionRepository.findByIdForUpdate(practiceSubmissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND));

        if (!practiceSubmission.getUser().getUserId().equals(user.getUserId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        // 평가 중이거나 채점이 끝난 풀이는 다시 채점하지 않는다.
        if (practiceSubmission.getStatus() != PracticeSubmissionStatus.FAILED) {
            throw new BusinessException(ErrorCode.PRACTICE_REGRADE_NOT_ALLOWED);
        }

        practiceSubmission.retryEvaluation();

        // 이 트랜잭션이 커밋된 뒤에 채점이 시작된다.
        applicationEventPublisher.publishEvent(new PracticeGradingRequestedEvent(practiceSubmissionId));

        return new PracticeRegradeResponse(practiceSubmissionId, practiceSubmission.getStatus());
    }

    /**
     * 연습 풀이 이력 목록 조회를 처리한다.
     * 본인의 풀이만 최신순으로 돌려주며, 분야·난이도·통과 여부로 거를 수 있다.
     * 페이지 번호는 0부터 시작하고, 보내지 않으면 첫 페이지를 20개씩 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceSubmissionListRequest 거를 조건과 페이지 번호·크기가 담긴 요청
     * @return 풀이 요약 목록과 페이지 정보가 담긴 응답
     * @throws BusinessException 참여자가 아닐 때
     *
     */
    @Transactional(readOnly = true)
    public PracticeSubmissionListResponse getList(Long memberId,
                                                  PracticeSubmissionListRequest practiceSubmissionListRequest) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        int page = practiceSubmissionListRequest.page() == null ? 0 : practiceSubmissionListRequest.page();
        int size = practiceSubmissionListRequest.size() == null
                ? DEFAULT_PAGE_SIZE : practiceSubmissionListRequest.size();

        Page<PracticeSubmission> practiceSubmissions = practiceSubmissionRepository.findPageByUserId(
                user.getUserId(),
                practiceSubmissionListRequest.fieldId(),
                practiceSubmissionListRequest.difficulty(),
                practiceSubmissionListRequest.passed(),
                PageRequest.of(page, size));

        List<PracticeSubmissionSummaryResponse> items = practiceSubmissions.getContent().stream()
                .map(practiceSubmission -> new PracticeSubmissionSummaryResponse(
                        practiceSubmission.getPracticeSubmissionId(),
                        practiceSubmission.getPracticeProblem().getPracticeProblemId(),
                        practiceSubmission.getPracticeProblem().getTitle(),
                        practiceSubmission.getPracticeProblem().getField().getFieldName(),
                        practiceSubmission.getPracticeProblem().getDifficulty(),
                        practiceSubmission.getStatus(),
                        practiceSubmission.getTotalScore(),
                        practiceSubmission.getPassed(),
                        practiceSubmission.getCreatedAt()))
                .toList();

        return new PracticeSubmissionListResponse(
                items, page, size, practiceSubmissions.getTotalElements(), practiceSubmissions.getTotalPages());
    }

    /**
     * 연습 풀이 이력 상세 조회를 처리한다.
     * 푼 문제, 제출한 답안, 평가 결과를 함께 돌려준다.
     * 이미 푼 문제이므로 문제의 공개 상태는 다시 확인하지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceSubmissionId 조회할 풀이 ID
     * @return 문제, 답안, 평가 결과가 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 풀이가 없거나, 본인의 풀이가 아닐 때
     *
     */
    @Transactional(readOnly = true)
    public PracticeSubmissionDetailResponse get(Long memberId, Long practiceSubmissionId) {
        PracticeSubmission practiceSubmission = findOwnSubmission(memberId, practiceSubmissionId);

        return new PracticeSubmissionDetailResponse(
                practiceSubmission.getPracticeSubmissionId(),
                practiceProblemService.toResponse(practiceSubmission.getPracticeProblem()),
                practiceSubmission.getContent(),
                practiceSubmission.getCreatedAt(),
                toEvaluationResponse(practiceSubmission));
    }

    /**
     * 연습 풀이 평가 결과 조회를 처리한다.
     * 채점이 끝난(DONE) 풀이만 점수와 항목별 결과를 돌려주고, 그 전에는 상태만 돌려준다.
     * 채점이 끝난 뒤이므로 판단 항목의 채점 조건 문장도 함께 보여 준다.
     * 찾기 항목의 정답 값과 해설은 이 문제를 통과한 적이 있는 참여자에게만 담는다.
     * 만점인데 모자라다고 쓴 총평과 판정 근거의 문장은 빼고 담는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceSubmissionId 조회할 풀이 ID
     * @return 상태, 총점, 통과 여부, 항목별 결과, 받은 포인트, 정답과 해설이 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 풀이가 없거나, 본인의 풀이가 아닐 때
     *
     */
    @Transactional(readOnly = true)
    public PracticeEvaluationResponse getEvaluation(Long memberId, Long practiceSubmissionId) {
        PracticeSubmission practiceSubmission = findOwnSubmission(memberId, practiceSubmissionId);

        return toEvaluationResponse(practiceSubmission);
    }

    private PracticeSubmission findOwnSubmission(Long memberId, Long practiceSubmissionId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        PracticeSubmission practiceSubmission = practiceSubmissionRepository.findWithProblemById(practiceSubmissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND));

        if (!practiceSubmission.getUser().getUserId().equals(user.getUserId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        return practiceSubmission;
    }

    private PracticeEvaluationResponse toEvaluationResponse(PracticeSubmission practiceSubmission) {
        if (practiceSubmission.getStatus() != PracticeSubmissionStatus.DONE) {
            return new PracticeEvaluationResponse(practiceSubmission.getStatus(), null, null, null, null, null, null,
                    null, null);
        }

        List<PracticeScore> practiceScores = practiceScoreRepository.findWithCriteriaBySubmission(practiceSubmission);
        List<PracticeScoreResponse> items = practiceScores.stream()
                .map(this::toScoreResponse)
                .toList();

        return new PracticeEvaluationResponse(
                practiceSubmission.getStatus(),
                practiceSubmission.getTotalScore(),
                practiceSubmission.getPracticeProblem().getPassScore(),
                practiceSubmission.getPassed(),
                PracticeFeedbackFilter.filterSummary(practiceSubmission.getSummary(), practiceScores),
                practiceSubmission.getEvaluatedAt(),
                items,
                pointRewardService.findReward(practiceSubmission),
                findModelAnswer(practiceSubmission));
    }

    private PracticeModelAnswerResponse findModelAnswer(PracticeSubmission practiceSubmission) {
        PracticeProblem practiceProblem = practiceSubmission.getPracticeProblem();

        // 정답을 먼저 보고 다시 내서 포인트를 받지 못하게, 이 문제를 통과한 적이 없으면 정답을 주지 않는다.
        // 포인트는 문제마다 처음 통과할 때 한 번만 주므로, 통과한 뒤에는 정답을 봐도 더 받을 포인트가 없다.
        if (!practiceSubmissionRepository.existsByUserAndPracticeProblemAndPassedTrue(
                practiceSubmission.getUser(), practiceProblem)) {
            return null;
        }

        List<PracticeModelAnswerItemResponse> items = practiceCriteriaRepository
                .findByPracticeProblemOrderByPracticeCriteriaIdAsc(practiceProblem).stream()
                .map(practiceCriteria -> new PracticeModelAnswerItemResponse(
                        practiceCriteria.getPracticeCriteriaId(),
                        practiceCriteria.getItemType(),
                        practiceCriteria.getItem(),
                        practiceCriteria.getExpectedValue(),
                        practiceCriteria.getConditions()))
                .toList();

        return new PracticeModelAnswerResponse(practiceProblem.getIntent(), items);
    }

    private PracticeScoreResponse toScoreResponse(PracticeScore practiceScore) {
        PracticeCriteria practiceCriteria = practiceScore.getPracticeCriteria();

        // 조건별 결과의 번호(1부터)가 평가 기준 conditions의 순서이므로 번호로 조건 문장을 찾는다.
        List<PracticeConditionCheckResponse> checks = practiceScore.getChecks() == null
                ? null
                : practiceScore.getChecks().stream()
                        .map(check -> new PracticeConditionCheckResponse(
                                check.no(),
                                practiceCriteria.getConditions().get(check.no() - 1),
                                practiceCriteria.getConditionReason(check.no()),
                                check.met(),
                                check.evidence()))
                        .toList();

        return new PracticeScoreResponse(
                practiceCriteria.getPracticeCriteriaId(),
                practiceCriteria.getItemType(),
                practiceCriteria.getItem(),
                practiceCriteria.getMaxScore(),
                practiceScore.getScore(),
                practiceScore.getVerdict(),
                PracticeFeedbackFilter.filterReason(practiceScore),
                checks);
    }
}
