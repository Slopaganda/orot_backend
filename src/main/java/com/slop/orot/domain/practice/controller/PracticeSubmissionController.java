package com.slop.orot.domain.practice.controller;

import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.service.PracticeSubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
}
