package com.slop.orot.domain.answerreview.controller;

import com.slop.orot.domain.answerreview.dto.AnswerReviewDetailResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListRequest;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSubmissionResponse;
import com.slop.orot.domain.answerreview.service.AnswerReviewQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/answer-reviews")
@RequiredArgsConstructor
public class AnswerReviewController {

    private final AnswerReviewQueryService answerReviewQueryService;

    /**
     * [MATCH-001] 답안 검토 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  상태 필터(review), 정렬(sort), 페이지 번호·크기 (모두 선택)
     * @return 200, 요약 숫자·필터별 개수·마감 문제 목록과 페이지 정보
     * */
    @GetMapping
    public ResponseEntity<AnswerReviewListResponse> getList(@AuthenticationPrincipal Long memberId,
                                                            @Valid @ModelAttribute AnswerReviewListRequest request) {
        return ResponseEntity.ok(answerReviewQueryService.getList(memberId, request));
    }

    /**
     * [MATCH-001, 002] 답안 검토 문제 상세 API
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 문제 ID
     * @return 200, 문제 정보와 통과 답안 목록
     * */
    @GetMapping("/{problemId}")
    public ResponseEntity<AnswerReviewDetailResponse> getDetail(@AuthenticationPrincipal Long memberId,
                                                                @PathVariable Long problemId) {
        return ResponseEntity.ok(answerReviewQueryService.getDetail(memberId, problemId));
    }

    /**
     * [MATCH-002, 003] 통과 답안 원문·첨부·연락처 상태 API
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 200, 답안 원문, AI 사용 내역, 첨부 목록, 연락처 상태
     * */
    @GetMapping("/{problemId}/submissions/{submissionId}")
    public ResponseEntity<AnswerReviewSubmissionResponse> getSubmission(@AuthenticationPrincipal Long memberId,
                                                                        @PathVariable Long problemId,
                                                                        @PathVariable Long submissionId) {
        return ResponseEntity.ok(answerReviewQueryService.getSubmission(memberId, problemId, submissionId));
    }
}
