package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminPracticeDetailResponse;
import com.slop.orot.domain.admin.dto.AdminPracticeSummaryResponse;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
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
     * 연습 문제 하나를 평가 기준과 함께 돌려준다.
     *
     * @param practiceProblemId 조회할 연습 문제 ID
     * @return 문제 내용, 검수 사유, 평가 기준
     * @throws BusinessException PRACTICE_PROBLEM_NOT_FOUND: 문제가 없을 때
     */
    @Transactional(readOnly = true)
    public AdminPracticeDetailResponse getProblem(Long practiceProblemId) {
        PracticeProblem problem = practiceProblemRepository.findByIdWithField(practiceProblemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND));

        return AdminPracticeDetailResponse.of(problem,
                practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem));
    }
}