package com.slop.orot.domain.problem.controller;

import com.slop.orot.domain.problem.dto.company.ProblemListRequest;
import com.slop.orot.domain.problem.dto.company.ProblemListResponse;
import com.slop.orot.domain.problem.dto.company.ProblemAnalyzeRequest;
import com.slop.orot.domain.problem.dto.company.ProblemAnalyzeResponse;
import com.slop.orot.domain.problem.dto.company.ProblemCreateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemCreateResponse;
import com.slop.orot.domain.problem.dto.company.ProblemDetailResponse;
import com.slop.orot.domain.problem.dto.company.ProblemPublishResponse;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateResponse;
import com.slop.orot.domain.problem.service.ProblemAnalysisService;
import com.slop.orot.domain.problem.service.ProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemCompanyController {

    private final ProblemService problemService;
    private final ProblemAnalysisService problemAnalysisService;

    /**
     * 문제 작성 API
     * 제목, 상황, 마감일, 풀이 제한 시간만 받아 임시 저장(DRAFT) 상태로 만든다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  작성 요청
     * @return 201 응답과 저장된 문제의 ID, 마지막 수정 시각
     * */
    @PostMapping
    public ResponseEntity<ProblemCreateResponse> createProblem(@AuthenticationPrincipal Long memberId,
                                                               @Valid @RequestBody ProblemCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(problemService.createProblem(memberId, request));
    }

    /**
     * 문제 수정(임시 저장) API
     * 보낸 값으로 모든 항목(태그, 분야 포함)을 덮어쓴다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 수정할 문제 ID
     * @param request   수정 요청
     * @return 수정된 문제의 ID와 마지막 수정 시각
     * */
    @PutMapping("/{problemId}")
    public ResponseEntity<ProblemUpdateResponse> updateProblem(@AuthenticationPrincipal Long memberId,
                                                               @PathVariable Long problemId,
                                                               @Valid @RequestBody ProblemUpdateRequest request) {
        return ResponseEntity.ok(problemService.updateProblem(memberId, problemId, request));
    }

    /**
     * 문제 삭제 API
     * 본인 기업의 임시 저장 문제만 삭제할 수 있다. 상태를 CANCELED로 바꾼다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 삭제할 문제 ID
     * @return 본문 없는 204
     * */
    @DeleteMapping("/{problemId}")
    public ResponseEntity<Void> deleteProblem(@AuthenticationPrincipal Long memberId,
                                              @PathVariable Long problemId) {
        problemService.deleteProblem(memberId, problemId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 문제 게시 API
     * 화면의 최신 값을 먼저 수정(임시 저장)으로 반영한 뒤 게시한다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 게시할 문제 ID
     * @param request   수정 요청과 같은 값
     * @return 게시된 문제의 ID와 게시 시각
     * */
    @PostMapping("/{problemId}/publish")
    public ResponseEntity<ProblemPublishResponse> publishProblem(@AuthenticationPrincipal Long memberId,
                                                                 @PathVariable Long problemId,
                                                                 @Valid @RequestBody ProblemUpdateRequest request) {
        return ResponseEntity.ok(problemService.publishProblem(memberId, problemId, request));
    }

    /**
     * 문제 분야·태그 추천 API
     * 작성 중인 제목, 상황, 요구사항을 AI에게 보내 추천받는다. 아무것도 저장하지 않는다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  추천 요청
     * @return 추천 분야와 태그
     * */
    @PostMapping("/analyze")
    public ResponseEntity<ProblemAnalyzeResponse> analyzeProblem(@AuthenticationPrincipal Long memberId,
                                                                 @Valid @RequestBody ProblemAnalyzeRequest request) {
        return ResponseEntity.ok(problemAnalysisService.analyze(memberId, request));
    }

    /**
     * 내 기업의 문제 목록 조회 API
     * 상태(DRAFT, OPEN, CLOSED 중 하나)는 필수이며, 상태별 정렬로 내려준다.
     * 임시 저장은 마지막 저장 최신순, 모집 중은 마감 임박순, 모집 마감은 최근 마감순이다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  상태(필수), 페이지 번호·크기(선택)
     * @return 문제 목록과 페이지 정보
     * */
    @GetMapping("/me")
    public ResponseEntity<ProblemListResponse> getMyProblems(@AuthenticationPrincipal Long memberId,
                                                               @Valid @ModelAttribute ProblemListRequest request) {
        return ResponseEntity.ok(problemService.getMyProblems(memberId, request));
    }

    /**
     * 내 기업의 문제 한 건 조회 API
     * 임시 저장한 문제를 이어서 수정할 때와 모집 중·마감 문제의 상세 화면에서 사용한다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 조회할 문제 ID
     * @return 문제의 전체 항목
     * */
    @GetMapping("/me/{problemId}")
    public ResponseEntity<ProblemDetailResponse> getMyProblem(@AuthenticationPrincipal Long memberId,
                                                              @PathVariable Long problemId) {
        return ResponseEntity.ok(problemService.getMyProblem(memberId, problemId));
    }
}
