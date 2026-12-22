package com.slop.orot.domain.village.controller;

import com.slop.orot.domain.village.dto.ItemListResponse;
import com.slop.orot.domain.village.service.ItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    /**
     * [GAME-006] 상점 아이템 목록 조회 API
     * 로그인한 회원이면 누구나 볼 수 있다.
     *
     * @return 탭별 아이템 목록
     * */
    @GetMapping
    public ResponseEntity<ItemListResponse> getItems() {
        return ResponseEntity.ok(itemService.getItems());
    }
}
