package com.slop.orot.domain.village.service;

import com.slop.orot.domain.village.dto.ItemListResponse;
import com.slop.orot.domain.village.dto.ItemResponse;
import com.slop.orot.domain.village.dto.ItemTabResponse;
import com.slop.orot.domain.village.entity.Item;
import com.slop.orot.domain.village.entity.ItemTab;
import com.slop.orot.domain.village.repository.ItemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ItemServiceTest {

    @Mock
    private ItemRepository itemRepository;
    @InjectMocks
    private ItemService itemService;

    @Test
    @DisplayName("아이템을 탭별로 묶고, 아이템이 없는 탭도 정해진 순서대로 돌려준다")
    void getItems() {
        given(itemRepository.findAllByOrderByPriceAscItemIdAsc()).willReturn(List.of(
                item(ItemTab.ROAD, "도로", 10, "road"),
                item(ItemTab.ROAD, "벚꽃길", 20, "blossom-road"),
                item(ItemTab.BUILDING, "유리 사옥", 30, "glass-office")));

        ItemListResponse response = itemService.getItems();

        assertThat(response.tabs()).extracting(ItemTabResponse::tabName)
                .containsExactly("건물", "가게", "자연", "소품", "길", "명소");
        assertThat(response.tabs().get(0).items()).extracting(ItemResponse::name).containsExactly("유리 사옥");
        assertThat(response.tabs().get(1).items()).isEmpty();
        assertThat(response.tabs().get(4).items()).extracting(ItemResponse::modelName)
                .containsExactly("road", "blossom-road");
    }

    private Item item(ItemTab tab, String name, int price, String modelName) {
        return Item.builder().tab(tab).name(name).description(name + " 설명").price(price).modelName(modelName).build();
    }
}
