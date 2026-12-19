package com.slop.orot.domain.admin.controller;

import com.slop.orot.domain.admin.dto.AdminEvaluationResponse;
import com.slop.orot.domain.admin.service.AdminEvaluationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/evaluations")
@RequiredArgsConstructor
public class AdminEvaluationController {

    private final AdminEvaluationService adminEvaluationService;

    /**
     * 실패한 AI 평가 목록 조회 API (관리자 전용)
     * 최근 순으로 돌려준다. 참여자는 익명 번호로만 식별한다.
     */
    @GetMapping("/failed")
    public ResponseEntity<List<AdminEvaluationResponse>> getFailedEvaluations() {
        return ResponseEntity.ok(adminEvaluationService.getFailedEvaluations());
    }

    /**
     * 실패한 AI 평가 재시도 API (관리자 전용)
     * 대기 상태로 되돌리고, 실제 평가는 스케줄러가 이어서 실행한다.
     *
     * @return 202, 본문 없음. FAILED가 아니면 409(NOT_FAILED), 없으면 404(EVALUATION_NOT_FOUND)
     */
    @PostMapping("/{evaluationId}/retry")
    public ResponseEntity<Void> retry(@PathVariable Long evaluationId) {
        adminEvaluationService.retry(evaluationId);
        return ResponseEntity.accepted().build();
    }
}