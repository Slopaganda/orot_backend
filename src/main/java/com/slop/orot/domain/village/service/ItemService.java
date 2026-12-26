package com.slop.orot.domain.village.service;

import com.slop.orot.domain.village.dto.ItemListResponse;
import com.slop.orot.domain.village.dto.ItemResponse;
import com.slop.orot.domain.village.dto.ItemTabResponse;
import com.slop.orot.domain.village.entity.Item;
import com.slop.orot.domain.village.entity.ItemTab;
import com.slop.orot.domain.village.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;

    /**
     * [GAME-006] 상점의 아이템을 탭별로 묶어 조회한다.
     * 탭은 정해진 순서대로 모두 돌려주고, 아이템이 없는 탭은 빈 목록으로 둔다.
     * 탭 안에서는 싼 아이템부터 돌려준다.
     *
     * @return 탭 여섯 개와 탭마다 파는 아이템
     */
    @Transactional(readOnly = true)
    public ItemListResponse getItems() {
        // 아이템을 한 번에 읽어 탭별로 모은다
        Map<ItemTab, List<ItemResponse>> itemsByTab = itemRepository.findAllByOrderByPriceAscItemIdAsc().stream()
                .collect(Collectors.groupingBy(
                        Item::getTab,
                        Collectors.mapping(ItemResponse::from, Collectors.toList())));

        // 탭 순서대로 응답을 만든다
        List<ItemTabResponse> tabs = Arrays.stream(ItemTab.values())
                .map(tab -> new ItemTabResponse(tab, tab.getTabName(), itemsByTab.getOrDefault(tab, List.of())))
                .toList();

        return new ItemListResponse(tabs);
    }
}
