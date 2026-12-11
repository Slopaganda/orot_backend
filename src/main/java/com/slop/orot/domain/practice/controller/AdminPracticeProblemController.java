package com.slop.orot.domain.practice.controller;

import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.domain.practice.service.PracticeProblemGenerationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/practice-problems")
@RequiredArgsConstructor
public class AdminPracticeProblemController {

    private final PracticeProblemGenerationService practiceProblemGenerationService;

    /**
     * 연습 문제 생성 API (관리자 전용)
     * LLM이 문제와 평가 기준표를 만들고, 서버가 형식 검증과 검수를 거쳐 저장한다.
     * 검수에 걸리면 확인 필요(NEEDS_CHECK)로 저장되어 참여자에게 출제되지 않는다.
     * LLM 응답을 기다리므로 1~3분, 다시 만들면 그 배수만큼 걸린다.
     *
     * @param practiceProblemGenerateRequest 분야, 난이도, 주제(선택)
     * @return 저장된 문제 ID, 상태, 검수 사유
     * */
    @PostMapping("/generate")
    public ResponseEntity<PracticeProblemGenerateResponse> generate(
            @Valid @RequestBody PracticeProblemGenerateRequest practiceProblemGenerateRequest) {
        PracticeProblemGenerateResponse practiceProblemGenerateResponse =
                practiceProblemGenerationService.generate(practiceProblemGenerateRequest);

        return ResponseEntity.status(HttpStatus.CREATED).body(practiceProblemGenerateResponse);
    }
}
