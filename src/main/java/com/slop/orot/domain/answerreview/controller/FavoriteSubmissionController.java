package com.slop.orot.domain.answerreview.controller;

import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListRequest;
import com.slop.orot.domain.answerreview.dto.FavoriteSubmissionListResponse;
import com.slop.orot.domain.answerreview.service.FavoriteSubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/answer-reviews")
@RequiredArgsConstructor
public class FavoriteSubmissionController {

    private final FavoriteSubmissionService favoriteSubmissionService;

    /**
     * 관심 풀이 모아 보기 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  페이지 번호·크기 (모두 선택)
     * @return 200, 최근에 담은 순서의 관심 풀이와 페이지 정보
     * */
    @GetMapping("/favorites")
    public ResponseEntity<FavoriteSubmissionListResponse> getFavorites(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute FavoriteSubmissionListRequest request) {
        return ResponseEntity.ok(favoriteSubmissionService.getList(memberId, request));
    }

    /**
     * 관심 풀이 담기 API
     * 이미 담은 풀이를 다시 담아도 204다. 승인된 기업이 자기 문제의 통과 답안만 담을 수 있다.
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 본문 없는 204
     * */
    @PutMapping("/{problemId}/submissions/{submissionId}/favorite")
    public ResponseEntity<Void> addFavorite(@AuthenticationPrincipal Long memberId,
                                            @PathVariable Long problemId,
                                            @PathVariable Long submissionId) {
        favoriteSubmissionService.add(memberId, problemId, submissionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 관심 풀이 빼기 API
     * 담지 않은 풀이를 빼도 204다.
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 본문 없는 204
     * */
    @DeleteMapping("/{problemId}/submissions/{submissionId}/favorite")
    public ResponseEntity<Void> removeFavorite(@AuthenticationPrincipal Long memberId,
                                               @PathVariable Long problemId,
                                               @PathVariable Long submissionId) {
        favoriteSubmissionService.remove(memberId, problemId, submissionId);
        return ResponseEntity.noContent().build();
    }
}
