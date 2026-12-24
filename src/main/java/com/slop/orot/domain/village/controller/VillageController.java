package com.slop.orot.domain.village.controller;

import com.slop.orot.domain.village.dto.PointHistoryRequest;
import com.slop.orot.domain.village.dto.PointHistoryResponse;
import com.slop.orot.domain.village.dto.VillageItemBuyRequest;
import com.slop.orot.domain.village.dto.VillageLayoutRequest;
import com.slop.orot.domain.village.dto.VillagePrivacyRequest;
import com.slop.orot.domain.village.dto.VillageResponse;
import com.slop.orot.domain.village.service.VillageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/village")
@RequiredArgsConstructor
public class VillageController {

    private final VillageService villageService;

    /**
     * [GAME-011] 내 마을 조회 API
     * 마을이 아직 없으면 빈 마을을 만들어 돌려준다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 내 마을
     * */
    @GetMapping
    public ResponseEntity<VillageResponse> getVillage(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(villageService.getVillage(memberId));
    }

    /**
     * [GAME-007] 아이템 구매 API
     * 산 아이템은 고른 칸에 바로 놓인다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 마을 버전, 살 아이템, 놓을 칸
     * @return 아이템이 놓인 마을
     * */
    @PostMapping("/items")
    public ResponseEntity<VillageResponse> buyItem(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody VillageItemBuyRequest request) {
        return ResponseEntity.ok(villageService.buyItem(memberId, request));
    }

    /**
     * [GAME-008, 009] 배치 저장 API
     * 보관함에 있는 것까지 내 아이템을 모두 받아 자리와 방향을 한 번에 저장한다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 마을 버전과 아이템별 자리, 방향
     * @return 배치가 바뀐 마을
     * */
    @PutMapping("/items")
    public ResponseEntity<VillageResponse> saveLayout(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody VillageLayoutRequest request) {
        return ResponseEntity.ok(villageService.saveLayout(memberId, request));
    }

    /**
     * 내 마을 비공개 설정 API
     * (예: PATCH /api/users/me/village/privacy {"isPrivate": true} 비공개, {"isPrivate": false} 공개)
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 비공개 여부
     * @return 설정이 바뀐 마을
     * */
    @PatchMapping("/privacy")
    public ResponseEntity<VillageResponse> changePrivacy(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody VillagePrivacyRequest request) {
        return ResponseEntity.ok(villageService.changePrivate(memberId, request.isPrivate()));
    }

    /**
     * [GAME-005] 포인트 내역 조회 API
     * 받은 포인트와 쓴 포인트를 최신순으로 돌려준다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 페이지 번호와 크기
     * @return 포인트 내역 한 페이지
     * */
    @GetMapping("/point-history")
    public ResponseEntity<PointHistoryResponse> getPointHistory(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute PointHistoryRequest request) {
        return ResponseEntity.ok(villageService.getPointHistory(memberId, request));
    }
}
