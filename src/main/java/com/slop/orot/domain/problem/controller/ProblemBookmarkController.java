package com.slop.orot.domain.problem.controller;

import com.slop.orot.domain.problem.service.ProblemBookmarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems/user/{problemId}/bookmark")
@RequiredArgsConstructor
public class ProblemBookmarkController {

    private final ProblemBookmarkService bookmarkService;

    /**
     * 관심 문제 담기 API
     * 이미 담은 문제를 다시 담아도 204다. 모집 중(OPEN)인 문제만 담을 수 있다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 담을 문제 ID
     * @return 본문 없는 204
     * */
    @PutMapping
    public ResponseEntity<Void> addBookmark(@AuthenticationPrincipal Long memberId, @PathVariable Long problemId) {
        bookmarkService.addBookmark(memberId, problemId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 관심 문제 해제 API
     * 담지 않은 문제를 빼도 204다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 뺄 문제 ID
     * @return 본문 없는 204
     * */
    @DeleteMapping
    public ResponseEntity<Void> removeBookmark(@AuthenticationPrincipal Long memberId, @PathVariable Long problemId) {
        bookmarkService.removeBookmark(memberId, problemId);
        return ResponseEntity.noContent().build();
    }
}
