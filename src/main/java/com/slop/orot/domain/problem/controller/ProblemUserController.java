package com.slop.orot.domain.problem.controller;

import com.slop.orot.domain.problem.dto.user.ProblemListRequest;
import com.slop.orot.domain.problem.dto.user.ProblemListResponse;
import com.slop.orot.domain.problem.dto.user.ProblemUserDetailResponse;
import com.slop.orot.domain.problem.service.ProblemUserService;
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
@RequestMapping("/api/problems/user")
@RequiredArgsConstructor
public class ProblemUserController {

    private final ProblemUserService problemUserService;

    /**
     * 문제 목록 조회 API
     * 모집 중(OPEN)인 문제를 검색어, 분야, 풀이 방식으로 거르고 정렬해서 내려준다.
     * 상황, 요구사항, 평가 기준은 내려주지 않는다.
     * 로그인 없이 호출할 수 있고, 로그인한 참여자에게는 문제마다 관심 문제로 담았는지(bookmarked)도 내려준다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄). 로그인하지 않았으면 null
     * @param request  검색어, 분야, 공개·비공개 포함 여부, 관심 문제만 보기, 정렬, 페이지 번호·크기 (모두 선택)
     * @return 문제 카드 목록과 페이지 정보
     * */
    @GetMapping
    public ResponseEntity<ProblemListResponse> getProblems(@AuthenticationPrincipal Long memberId,
                                                           @Valid @ModelAttribute ProblemListRequest request) {
        return ResponseEntity.ok(problemUserService.getProblems(memberId, request));
    }

    /**
     * 문제 상세 조회 API
     * 모집 중(OPEN)인 문제의 본문과 출제 기업 정보를 내려준다. 마감된 문제는 볼 수 없다.
     * 평가 기준은 내려주지 않는다. 볼 수 없는 문제는 없는 문제와 같은 404다.
     * 로그인한 참여자가 이 문제를 담았는지(bookmarked)도 내려준다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 조회할 문제 ID
     * @return 문제 본문, 분야, 태그, 일정, 출제 기업 정보, 담음 여부
     * */
    @GetMapping("/{problemId}")
    public ResponseEntity<ProblemUserDetailResponse> getProblem(@AuthenticationPrincipal Long memberId,
                                                                @PathVariable Long problemId) {
        return ResponseEntity.ok(problemUserService.getProblem(memberId, problemId));
    }
}
