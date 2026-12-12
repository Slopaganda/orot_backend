package com.slop.orot.domain.problem.controller;

import com.slop.orot.domain.problem.dto.company.ProblemCreateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemCreateResponse;
import com.slop.orot.domain.problem.dto.company.ProblemDetailResponse;
import com.slop.orot.domain.problem.dto.company.ProblemPublishResponse;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateResponse;
import com.slop.orot.domain.problem.service.ProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemController {

    private final ProblemService problemService;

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
     * 내 기업의 문제 한 건 조회 API
     * 임시 저장한 문제를 이어서 수정할 때 사용한다.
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
