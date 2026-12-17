package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.evaluation.dto.CompanyEvaluationResponse;
import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.dto.ParticipantEvaluationResponse;
import com.slop.orot.domain.evaluation.dto.PassedSubmissionListResponse;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EvaluationQueryService {

    // 제출한 적이 있는 풀이. 이 상태인데 평가 행이 없으면 아직 평가 전(PENDING)이다.
    private static final EnumSet<SubmissionStatus> SUBMITTED_STATUSES = EnumSet.of(
            SubmissionStatus.SUBMITTED, SubmissionStatus.EVALUATING, SubmissionStatus.PASSED, SubmissionStatus.FAILED);

    private final SubmissionRepository submissionRepository;
    private final EvaluationRepository evaluationRepository;
    private final ProblemRepository problemRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final JsonMapper jsonMapper;

    /**
     * [API-EVAL-01] 내 풀이의 평가 결과
     * 제출했지만 아직 평가 전이면 PENDING으로 돌려준다. 남의 풀이와 제출하지 않은 풀이는 404
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 풀이 ID
     * @return 평가 상태, 합격 여부, 참여자용 피드백, 평가 시각
     * @throws BusinessException 참여자가 아니거나, 본인 풀이가 없거나, 제출하지 않은 풀이일 때
     * */
    @Transactional(readOnly = true)
    public ParticipantEvaluationResponse getMine(Long memberId, Long submissionId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        Submission submission = submissionRepository.findBySubmissionIdAndUserUserId(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        if (!SUBMITTED_STATUSES.contains(submission.getStatus())) {
            throw new BusinessException(ErrorCode.EVALUATION_NOT_FOUND);
        }

        return evaluationRepository.findBySubmissionSubmissionId(submissionId)
                .map(evaluation -> ParticipantEvaluationResponse.from(submissionId, evaluation))
                .orElseGet(() -> ParticipantEvaluationResponse.pending(submissionId));
    }

    /**
     * [API-EVAL-02] 내 기업 문제의 합격 풀이 목록
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 문제 ID
     * @return 합격 풀이의 익명 번호, 제출 시각, 평가 시각
     * @throws BusinessException 기업 회원이 아니거나, 내 기업의 문제가 아닐 때(404)
     * */
    @Transactional(readOnly = true)
    public PassedSubmissionListResponse getPassedSubmissions(Long memberId, Long problemId) {
        Problem problem = findOwnProblem(memberId, problemId);

        List<Submission> submissions = submissionRepository.findByProblemProblemIdAndStatusOrderBySubmittedAtAsc(
                problem.getProblemId(), SubmissionStatus.PASSED);
        // 평가를 한 번에 읽어 N+1을 막는다.
        Map<Long, Evaluation> evaluations = evaluationRepository.findBySubmissionSubmissionIdIn(
                        submissions.stream().map(Submission::getSubmissionId).toList()).stream()
                .collect(Collectors.toMap(e -> e.getSubmission().getSubmissionId(), Function.identity()));

        List<PassedSubmissionListResponse.Item> items = submissions.stream()
                .map(s -> PassedSubmissionListResponse.Item.from(s, evaluations.get(s.getSubmissionId())))
                .toList();
        return new PassedSubmissionListResponse(problem.getProblemId(), items);
    }

    /**
     * [API-EVAL-03] 내 기업 문제의 합격 풀이 평가 상세
     *
     * @param memberId     로그인한 회원 ID
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 항목별 판정과 인용, 기업용 상세 요약
     * @throws BusinessException 내 기업의 문제가 아니거나, 이 문제의 합격 풀이가 아닐 때(404)
     * */
    @Transactional(readOnly = true)
    public CompanyEvaluationResponse getCompanyEvaluation(Long memberId, Long problemId, Long submissionId) {
        Problem problem = findOwnProblem(memberId, problemId);
        Submission submission = submissionRepository.findBySubmissionIdAndProblemProblemIdAndStatus(
                        submissionId, problem.getProblemId(), SubmissionStatus.PASSED)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        Evaluation evaluation = evaluationRepository.findBySubmissionSubmissionId(submissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVALUATION_NOT_FOUND));

        EvaluationDetails details = evaluation.getDetails() == null
                ? null
                : jsonMapper.readValue(evaluation.getDetails(), EvaluationDetails.class);
        return CompanyEvaluationResponse.from(submission, evaluation, details);
    }

    // 남의 기업 문제는 있는지도 숨기려고 404로 응답한다.
    private Problem findOwnProblem(Long memberId, Long problemId) {
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        return problemRepository.findById(problemId)
                .filter(problem -> problem.getCompany().getCompanyId().equals(company.getCompanyId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));
    }
}
