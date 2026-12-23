package com.slop.orot.domain.practice.controller;

import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.domain.practice.service.AdminPracticeProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/practice-problems")
@RequiredArgsConstructor
public class AdminPracticeProblemController {

    private final AdminPracticeProblemService adminPracticeProblemService;

    /**
     * 연습 문제 생성 API (관리자 전용)
     * LLM이 문제와 평가 기준표를 만들고, 서버가 형식 검증과 검수를 거쳐 저장한다.
     * 검수를 통과해도 확인 필요(NEEDS_CHECK)로 저장되고, 관리자가 공개해야 참여자에게 출제된다.
     * LLM 응답을 기다리므로 1~3분, 다시 만들면 그 배수만큼 걸린다.
     * 관리자가 아니면 403(ACCESS_DENIED)이다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceProblemGenerateRequest 분야, 난이도, 주제(선택)
     * @return 저장된 문제 ID, 상태, 검수 사유
     * */
    @PostMapping("/generate")
    public ResponseEntity<PracticeProblemGenerateResponse> generate(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody PracticeProblemGenerateRequest practiceProblemGenerateRequest) {
        PracticeProblemGenerateResponse practiceProblemGenerateResponse =
                adminPracticeProblemService.generate(memberId, practiceProblemGenerateRequest);

        return ResponseEntity.status(HttpStatus.CREATED).body(practiceProblemGenerateResponse);
    }
}
