package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.ReviewState;
import com.slop.orot.domain.answerreview.repository.AnswerReviewStatsRepository;
import com.slop.orot.domain.answerreview.repository.ProblemReviewStats;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * [MATCH-001~003] 답안 검토 API의 공통 접근 확인.
 * 남의 문제, 마감하지 않은 문제, 아직 AI 평가 중인 문제의 답안은 있는지도 숨기려고 404로 응답한다.
 * */
@Component
@RequiredArgsConstructor
public class AnswerReviewAccessChecker {

    private final CompanyRepository companyRepository;
    private final ProblemRepository problemRepository;
    private final AnswerReviewStatsRepository answerReviewStatsRepository;

    /**
     * @param memberId 로그인한 회원 ID
     * @return 로그인한 회원의 기업
     * @throws BusinessException 기업 회원이 아닐 때
     * */
    public Company findCompany(Long memberId) {
        return companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }

    /**
     * @param company   로그인한 회원의 기업
     * @param problemId 문제 ID
     * @return 내 기업의 마감 문제
     * @throws BusinessException 남의 문제거나 마감(CLOSED)하지 않은 문제일 때(404)
     * */
    public Problem findOwnClosedProblem(Company company, Long problemId) {
        return problemRepository.findById(problemId)
                .filter(problem -> problem.getCompany().getCompanyId().equals(company.getCompanyId()))
                .filter(problem -> problem.getStatus() == ProblemStatus.CLOSED)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));
    }

    /**
     * @param company   로그인한 회원의 기업
     * @param problemId 문제 ID
     * @return 이 문제의 답안 개수 집계
     * @throws BusinessException 내 기업의 마감 문제가 아닐 때(404)
     * */
    public ProblemReviewStats findStats(Company company, Long problemId) {
        return answerReviewStatsRepository.findOne(company.getCompanyId(), problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));
    }

    /**
     * 평가가 모두 끝나기 전에는 목록에 통과 답안을 보여 주지 않으므로, 답안 하나를 다루는 API도 같은 기준으로 막는다.
     *
     * @param company   로그인한 회원의 기업
     * @param problemId 문제 ID
     * @throws BusinessException 내 기업의 마감 문제가 아니거나(404), 아직 AI 평가 중일 때(404)
     * */
    public void checkReviewable(Company company, Long problemId) {
        findOwnClosedProblem(company, problemId);
        if (findStats(company, problemId).reviewState() == ReviewState.EVALUATING) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND);
        }
    }
}
