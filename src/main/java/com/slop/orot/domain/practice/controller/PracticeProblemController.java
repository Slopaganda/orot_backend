package com.slop.orot.domain.practice.controller;

import com.slop.orot.domain.practice.dto.PracticeProblemDrawRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemResponse;
import com.slop.orot.domain.practice.service.PracticeProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/practice/problems")
@RequiredArgsConstructor
public class PracticeProblemController {

    private final PracticeProblemService practiceProblemService;

    /**
     * 연습 문제 랜덤 출제 API
     * 호출할 때마다 다른 문제가 나오므로 GET 대신 POST 사용
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceProblemDrawRequest 분야, 난이도, 푼 문제 제외 여부가 담긴 출제 요청
     * @return 뽑힌 문제와 평가 기준이 담긴 응답
     * */
    @PostMapping("/draw")
    public ResponseEntity<PracticeProblemResponse> draw(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody PracticeProblemDrawRequest practiceProblemDrawRequest) {
        PracticeProblemResponse practiceProblemResponse =
                practiceProblemService.draw(memberId, practiceProblemDrawRequest);

        return ResponseEntity.ok(practiceProblemResponse);
    }

    /**
     * 연습 문제 상세 조회 API
     * 다시 풀기에서 같은 문제를 열 때 사용
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param practiceProblemId 조회할 연습 문제 ID
     * @return 문제와 평가 기준이 담긴 응답
     * */
    @GetMapping("/{practiceProblemId}")
    public ResponseEntity<PracticeProblemResponse> get(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long practiceProblemId) {
        PracticeProblemResponse practiceProblemResponse =
                practiceProblemService.get(memberId, practiceProblemId);

        return ResponseEntity.ok(practiceProblemResponse);
    }
}
