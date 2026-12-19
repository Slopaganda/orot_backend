package com.slop.orot.domain.submission.controller;

import com.slop.orot.domain.submission.dto.MySubmissionDetailResponse;
import com.slop.orot.domain.submission.dto.SubmissionCreateRequest;
import com.slop.orot.domain.submission.dto.SubmissionCreateResponse;
import com.slop.orot.domain.submission.dto.SubmissionListRequest;
import com.slop.orot.domain.submission.dto.SubmissionListResponse;
import com.slop.orot.domain.submission.dto.SubmissionResponse;
import com.slop.orot.domain.submission.dto.SubmissionSaveRequest;
import com.slop.orot.domain.submission.dto.SubmissionSaveResponse;
import com.slop.orot.domain.submission.dto.SubmissionSubmitRequest;
import com.slop.orot.domain.submission.dto.SubmissionSubmitResponse;
import com.slop.orot.domain.submission.service.SubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/submissions")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;

    /**
     * [API-SUB-01] 풀이 시작(참여하기) API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionCreateRequest 참여할 문제 ID
     * @return 201, 풀이 ID·상태(DRAFT)·마감 시각
     */
    @PostMapping
    public ResponseEntity<SubmissionCreateResponse> start(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody SubmissionCreateRequest submissionCreateRequest) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(submissionService.start(memberId, submissionCreateRequest));
    }

    /**
     * [API-SUB-02] 임시 저장 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 저장할 풀이 ID
     * @param submissionSaveRequest 본문과 AI 사용 내역
     * @return 200, 풀이 ID·상태(DRAFT)·저장 시각
     */
    @PatchMapping("/{submissionId}")
    public ResponseEntity<SubmissionSaveResponse> saveDraft(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId,
            @Valid @RequestBody SubmissionSaveRequest submissionSaveRequest) {
        return ResponseEntity.ok(submissionService.saveDraft(memberId, submissionId, submissionSaveRequest));
    }
    /**
     * [API-SUB-03] 풀이 제출 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 제출할 풀이 ID
     * @param submissionSubmitRequest 본문과 AI 사용 내역
     * @return 200, 풀이 ID·상태(SUBMITTED)·익명 번호·제출 시각
     */
    @PostMapping("/{submissionId}/submit")
    public ResponseEntity<SubmissionSubmitResponse> submit(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId,
            @Valid @RequestBody SubmissionSubmitRequest submissionSubmitRequest) {
        return ResponseEntity.ok(submissionService.submit(memberId, submissionId, submissionSubmitRequest));
    }

    /**
     * [API-SUB-05] 풀이 상세·상태 조회 API (임시 저장 불러오기 포함)
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 조회할 풀이 ID
     * @return 200, 풀이 상세·평가 상태·첨부 목록
     */
    @GetMapping("/{submissionId}")
    public ResponseEntity<SubmissionResponse> get(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId) {
        return ResponseEntity.ok(submissionService.get(memberId, submissionId));
    }

    /**
     * [API-SUB-11] 마이페이지 풀이 상세 API. 비공개 문제면 문제 내용과 답안은 null이다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 조회할 풀이 ID
     * @return 200, 문제 정보·공개 여부·(공개일 때) 문제 내용과 답안·AI 피드백
     */
    @GetMapping("/{submissionId}/detail")
    public ResponseEntity<MySubmissionDetailResponse> getMyDetail(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId) {
        return ResponseEntity.ok(submissionService.getMyDetail(memberId, submissionId));
    }

    /**
     * [API-SUB-06] 내 제출 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionListRequest 문제 ID, 상태(여러 개 가능), 페이지 번호·크기가 담긴 쿼리 파라미터
     * @return 200, 풀이 요약 목록과 페이지 정보
     */
    @GetMapping
    public ResponseEntity<SubmissionListResponse> getList(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute SubmissionListRequest submissionListRequest) {
        return ResponseEntity.ok(submissionService.getList(memberId, submissionListRequest));
    }

    /**
     * [API-SUB-07] 제출 취소 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 취소할 풀이 ID
     * @return 204
     */
    @DeleteMapping("/{submissionId}")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId) {
        submissionService.cancel(memberId, submissionId);
        return ResponseEntity.noContent().build();
    }
}
