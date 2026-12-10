package com.slop.orot.domain.practice.controller;

import com.slop.orot.domain.practice.dto.PracticeEvaluationResponse;
import com.slop.orot.domain.practice.dto.PracticeRegradeResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionDetailResponse;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionListResponse;
import com.slop.orot.domain.practice.service.PracticeSubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/practice")
@RequiredArgsConstructor
public class PracticeSubmissionController {

    private final PracticeSubmissionService practiceSubmissionService;

    /**
     * 연습 문제 풀이 제출 API
     * 평가는 제출 뒤에 따로 진행되므로 201 대신 202로 응답
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceProblemId 푼 연습 문제 ID
     * @param practiceSubmissionCreateRequest 답안이 담긴 제출 요청
     * @return 저장된 제출 건의 ID와 상태(EVALUATING)가 담긴 응답
     * */
    @PostMapping("/problems/{practiceProblemId}/submissions")
    public ResponseEntity<PracticeSubmissionCreateResponse> submit(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long practiceProblemId,
            @Valid @RequestBody PracticeSubmissionCreateRequest practiceSubmissionCreateRequest) {
        PracticeSubmissionCreateResponse practiceSubmissionCreateResponse =
                practiceSubmissionService.submit(memberId, practiceProblemId, practiceSubmissionCreateRequest);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(practiceSubmissionCreateResponse);
    }

    /**
     * 연습 풀이 이력 목록 조회 API
     * 본인의 풀이만 최신순으로 조회
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceSubmissionListRequest 분야, 난이도, 통과 여부, 페이지 번호·크기가 담긴 쿼리 파라미터
     * @return 풀이 요약 목록과 페이지 정보가 담긴 응답
     * */
    @GetMapping("/submissions")
    public ResponseEntity<PracticeSubmissionListResponse> getList(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute PracticeSubmissionListRequest practiceSubmissionListRequest) {
        PracticeSubmissionListResponse practiceSubmissionListResponse =
                practiceSubmissionService.getList(memberId, practiceSubmissionListRequest);

        return ResponseEntity.ok(practiceSubmissionListResponse);
    }

    /**
     * 연습 풀이 이력 상세 조회 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceSubmissionId 조회할 풀이 ID
     * @return 문제, 제출한 답안, 평가 결과가 담긴 응답
     * */
    @GetMapping("/submissions/{practiceSubmissionId}")
    public ResponseEntity<PracticeSubmissionDetailResponse> get(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long practiceSubmissionId) {
        PracticeSubmissionDetailResponse practiceSubmissionDetailResponse =
                practiceSubmissionService.get(memberId, practiceSubmissionId);

        return ResponseEntity.ok(practiceSubmissionDetailResponse);
    }

    /**
     * 연습 풀이 평가 결과 조회 API
     * 제출한 뒤 채점이 끝났는지 확인할 때도 사용
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceSubmissionId 조회할 풀이 ID
     * @return 상태, 총점, 통과 여부, 항목별 결과가 담긴 응답 (채점 전이면 상태만)
     * */
    @GetMapping("/submissions/{practiceSubmissionId}/evaluation")
    public ResponseEntity<PracticeEvaluationResponse> getEvaluation(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long practiceSubmissionId) {
        PracticeEvaluationResponse practiceEvaluationResponse =
                practiceSubmissionService.getEvaluation(memberId, practiceSubmissionId);

        return ResponseEntity.ok(practiceEvaluationResponse);
    }

    /**
     * 연습 풀이 다시 채점 API
     * 채점에 실패한(FAILED) 본인 풀이만 요청 가능하며, 답안은 다시 받지 않고 저장된 답안을 채점
     * 채점은 요청 뒤에 따로 진행되므로 202로 응답
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceSubmissionId 다시 채점할 풀이 ID
     * @return 풀이 ID와 상태(EVALUATING)가 담긴 응답
     * */
    @PostMapping("/submissions/{practiceSubmissionId}/regrade")
    public ResponseEntity<PracticeRegradeResponse> regrade(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long practiceSubmissionId) {
        PracticeRegradeResponse practiceRegradeResponse =
                practiceSubmissionService.regrade(memberId, practiceSubmissionId);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(practiceRegradeResponse);
    }
}
