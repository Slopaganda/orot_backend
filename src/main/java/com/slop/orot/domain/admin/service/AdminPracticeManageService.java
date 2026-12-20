package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminPracticeDetailResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeSummaryResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeUpdateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeProblemStatus;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeProblemReviewer;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자의 연습 문제 관리 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 * */
@Service
@RequiredArgsConstructor
public class AdminPracticeManageService {

    private final PracticeProblemRepository practiceProblemRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;
    private final PracticeProblemReviewer practiceProblemReviewer;
    private final PracticeSubmissionRepository practiceSubmissionRepository;

    /**
     * 연습 문제 하나를 평가 기준과 함께 돌려준다.
     *
     * @param practiceProblemId 조회할 연습 문제 ID
     * @return 문제 내용, 검수 사유, 평가 기준
     * @throws BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때
     */
    @Transactional(readOnly = true)
    public AdminPracticeDetailResponse getProblem(Long practiceProblemId) {
        return toDetail(findProblem(practiceProblemId));
    }

    /**
     * 모든 연습 문제를 최근에 만든 것부터 돌려준다.
     *
     * @return 연습 문제 목록. 없으면 빈 목록
     */
    @Transactional(readOnly = true)
    public List<AdminPracticeSummaryResponse> getProblems() {
        return practiceProblemRepository.findAllWithField().stream()
                .map(AdminPracticeSummaryResponse::from)
                .toList();
    }

    /**
     * 확인 필요(NEEDS_CHECK) 상태인 연습 문제의 제목·상황·요구사항을 고친다. 평가 기준은 고치지 않는다.
     * 공개된 문제는 참여자가 이미 받아 갔을 수 있어 고치지 않는다.
     * 공개를 요청하면 숫자 검사를 다시 하고, 걸리면 확인 필요로 두고 사유를 남긴다.
     *
     * @param practiceProblemId 고칠 연습 문제 ID
     * @param request 제목, 상황, 요구사항, 공개 여부
     * @return 저장한 뒤의 문제 내용. 검사 결과는 status와 checkReason으로 알 수 있다
     * @throws BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때,
     *                           PRACTICE_PROBLEM_NOT_EDITABLE: 공개된 문제일 때,
     *                           PRACTICE_PROBLEM_HAS_SUBMISSIONS: 제출한 풀이가 있을 때
     */
    @Transactional
    public AdminPracticeDetailResponse updateProblem(Long practiceProblemId, AdminPracticeUpdateRequest request) {
        PracticeProblem problem = findProblem(practiceProblemId);

        if (problem.getStatus() == PracticeProblemStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_EDITABLE);
        }
        // 제출한 풀이는 현재 본문으로 채점하므로, 풀이가 있으면 본문을 바꾸지 않는다
        if (practiceSubmissionRepository.existsByPracticeProblem(problem)) {
            throw new BusinessException(ErrorCode.PRACTICE_PROBLEM_HAS_SUBMISSIONS);
        }

        problem.edit(request.title(), request.situation(), request.requirement());

        if (request.publish()) {
            List<String> reasons = checkNumbers(problem);
            if (reasons.isEmpty()) {
                problem.publish();
            } else {
                problem.holdForCheck(String.join("\n", reasons));
            }
        }
        return toDetail(problem);
    }

    /**
     * 연습 문제를 분야와 함께 찾는다.
     *
     * @param practiceProblemId 찾을 연습 문제 ID
     * @return 찾은 연습 문제
     * @throws BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때
     */
    private PracticeProblem findProblem(Long practiceProblemId) {
        return practiceProblemRepository.findByIdWithField(practiceProblemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND));
    }

    /**
     * 연습 문제에 평가 기준을 붙여 상세 응답으로 바꾼다.
     *
     * @param problem 응답으로 바꿀 연습 문제
     * @return 문제 내용과 평가 기준
     */
    private AdminPracticeDetailResponse toDetail(PracticeProblem problem) {
        return AdminPracticeDetailResponse.of(problem,
                practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem));
    }

    /**
     * 출제 때 쓰는 검사기로 계산식의 숫자를 검사한다.
     * 단서 인용은 따로 저장돼 있지 않아 빈 목록으로 넘긴다.
     *
     * @param problem 검사할 연습 문제
     * @return 확인이 필요한 사유 목록. 통과하면 빈 목록
     */
    private List<String> checkNumbers(PracticeProblem problem) {
        List<String> formulas = problem.getFormula().lines()
                .filter(line -> !line.isBlank())
                .toList();
        PracticeProblemDraft draft = new PracticeProblemDraft(problem.getTitle(), problem.getSituation(),
                problem.getRequirement(), List.of(), formulas,
                problem.getEstimatedMinutes(), problem.getPassScore(), List.of());
        try {
            return practiceProblemReviewer.review(draft);
        } catch (IllegalArgumentException e) {
            // 읽을 수 없는 계산식은 500 대신 검수 사유로 남긴다
            return List.of(e.getMessage());
        }
    }
}