package com.slop.orot.domain.evaluation.controller;

import com.slop.orot.domain.evaluation.dto.ParticipantEvaluationResponse;
import com.slop.orot.domain.evaluation.service.EvaluationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/submissions")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationQueryService evaluationQueryService;

    /**
     * [API-EVAL-01] 내 풀이의 평가 결과 API
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 풀이 ID
     * @return 200, 평가 상태·합격 여부·참여자용 피드백·평가 시각. 평가 전이면 status=PENDING
     * */
    @GetMapping("/{submissionId}/evaluation")
    public ResponseEntity<ParticipantEvaluationResponse> getMyEvaluation(@AuthenticationPrincipal Long memberId,
                                                                         @PathVariable Long submissionId) {
        return ResponseEntity.ok(evaluationQueryService.getMine(memberId, submissionId));
    }
}
