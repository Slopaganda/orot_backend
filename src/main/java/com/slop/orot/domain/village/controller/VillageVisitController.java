package com.slop.orot.domain.village.controller;

import com.slop.orot.domain.village.dto.VillageVisitRequest;
import com.slop.orot.domain.village.dto.VillageVisitResponse;
import com.slop.orot.domain.village.service.VillageVisitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/villages")
@RequiredArgsConstructor
public class VillageVisitController {

    private final VillageVisitService villageVisitService;

    /**
     * 닉네임으로 다른 회원의 마을 구경 API
     * (예: GET /api/users/villages?nickname=범수)
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 찾아갈 회원의 닉네임
     * @return 구경할 마을
     * */
    @GetMapping
    public ResponseEntity<VillageVisitResponse> visitByNickname(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute VillageVisitRequest request) {
        return ResponseEntity.ok(villageVisitService.visitByNickname(memberId, request.nickname()));
    }

    /**
     * 무작위로 다른 회원의 마을 구경 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param current 지금 구경 중인 마을의 닉네임, 처음이면 비워 둔다
     * @return 구경할 마을
     * */
    @GetMapping("/random")
    public ResponseEntity<VillageVisitResponse> visitRandom(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) String current) {
        return ResponseEntity.ok(villageVisitService.visitRandom(memberId, current));
    }
}
