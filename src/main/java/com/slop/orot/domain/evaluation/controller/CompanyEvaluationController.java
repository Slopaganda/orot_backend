package com.slop.orot.domain.evaluation.controller;

import com.slop.orot.domain.evaluation.dto.CompanyEvaluationResponse;
import com.slop.orot.domain.evaluation.dto.PassedSubmissionListResponse;
import com.slop.orot.domain.evaluation.service.EvaluationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems/me/{problemId}/submissions")
@RequiredArgsConstructor
public class CompanyEvaluationController {

    private final EvaluationQueryService evaluationQueryService;

    /**
     * [API-EVAL-02] 내 기업 문제의 합격 풀이 목록 API
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 문제 ID
     * @return 200, 합격 풀이의 익명 번호·제출 시각·평가 시각
     * */
    @GetMapping
    public ResponseEntity<PassedSubmissionListResponse> getPassedSubmissions(@AuthenticationPrincipal Long memberId,
                                                                             @PathVariable Long problemId) {
        return ResponseEntity.ok(evaluationQueryService.getPassedSubmissions(memberId, problemId));
    }

    /**
     * [API-EVAL-03] 합격 풀이의 평가 상세 API
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 200, 항목별 판정·인용·기업용 상세 요약
     * */
    @GetMapping("/{submissionId}/evaluation")
    public ResponseEntity<CompanyEvaluationResponse> getEvaluation(@AuthenticationPrincipal Long memberId,
                                                                   @PathVariable Long problemId,
                                                                   @PathVariable Long submissionId) {
        return ResponseEntity.ok(evaluationQueryService.getCompanyEvaluation(memberId, problemId, submissionId));
    }
}
