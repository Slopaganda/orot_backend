package com.slop.orot.domain.problem.controller;

import com.slop.orot.domain.problem.dto.user.ProblemListRequest;
import com.slop.orot.domain.problem.dto.user.ProblemListResponse;
import com.slop.orot.domain.problem.service.ProblemUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemUserController {

    private final ProblemUserService problemUserService;

    /**
     * 문제 목록 조회 API
     * 모집 중(OPEN)인 문제를 검색어, 분야, 풀이 방식으로 거르고 정렬해서 내려준다.
     * 상황, 요구사항, 평가 기준은 내려주지 않는다.
     *
     * @param request 검색어, 분야, 공개·비공개 포함 여부, 정렬, 페이지 번호·크기 (모두 선택)
     * @return 문제 카드 목록과 페이지 정보
     * */
    @GetMapping
    public ResponseEntity<ProblemListResponse> getProblems(@Valid @ModelAttribute ProblemListRequest request) {
        return ResponseEntity.ok(problemUserService.getProblems(request));
    }
}
