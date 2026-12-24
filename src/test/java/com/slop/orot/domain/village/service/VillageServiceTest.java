package com.slop.orot.domain.village.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.PointHistoryRequest;
import com.slop.orot.domain.village.dto.PointHistoryResponse;
import com.slop.orot.domain.village.dto.VillageItemBuyRequest;
import com.slop.orot.domain.village.dto.VillageLayoutRequest;
import com.slop.orot.domain.village.dto.VillagePlacementRequest;
import com.slop.orot.domain.village.dto.VillageResponse;
import com.slop.orot.domain.village.entity.Item;
import com.slop.orot.domain.village.entity.ItemTab;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageItem;
import com.slop.orot.domain.village.repository.ItemRepository;
import com.slop.orot.domain.village.repository.PointHistoryRepository;
import com.slop.orot.domain.village.repository.VillageItemRepository;
import com.slop.orot.domain.village.repository.VillageRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class VillageServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long USER_ID = 3L;
    private static final Long ITEM_ID = 7L;
    private static final int VERSION = 4;

    @Mock
    private VillageRepository villageRepository;
    @Mock
    private VillageItemRepository villageItemRepository;
    @Mock
    private ItemRepository itemRepository;
    @Mock
    private PointHistoryRepository pointHistoryRepository;
    @Mock
    private FieldRepository fieldRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private VillageService villageService;

    private Member member;
    private Village village;
    private Item item;
    // 마을에 들어 있는 아이템. 저장하면 여기에 더해진다
    private final List<VillageItem> villageItems = new ArrayList<>();

    @BeforeEach
    void setUp() {
        member = mock(Member.class);
        User user = User.builder().member(member).nickname("범수").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        village = Village.builder().user(user).build();
        ReflectionTestUtils.setField(village, "version", VERSION);
        item = Item.builder().tab(ItemTab.SHOP).name("카페").description("설명").price(25).modelName("cafe").build();
        ReflectionTestUtils.setField(item, "itemId", ITEM_ID);

        lenient().when(member.getStatus()).thenReturn(MemberStatus.ACTIVE);
        lenient().when(userRepository.findByMember_MemberId(MEMBER_ID)).thenReturn(Optional.of(user));
        lenient().when(villageRepository.getOrCreateForUpdate(USER_ID)).thenReturn(village);
        lenient().when(villageItemRepository.findAllWithItem(village)).thenReturn(villageItems);
        lenient().when(villageItemRepository.save(any(VillageItem.class))).thenAnswer(invocation -> {
            villageItems.add(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        lenient().when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
        lenient().when(fieldRepository.findAll(any(Sort.class))).thenReturn(List.of(field(1L, "백엔드"), field(2L, "보안")));
    }

    @Test
    @DisplayName("포인트를 받은 적이 없는 마을은 레벨 0, 칭호 없음, 5칸 땅이고 모든 분야가 0점이다")
    void getVillage_empty() {
        VillageResponse response = villageService.getVillage(MEMBER_ID);

        assertThat(response.level()).isZero();
        assertThat(response.title()).isNull();
        assertThat(response.landSize()).isEqualTo(5);
        assertThat(response.nextLevelPoint()).isEqualTo(100);
        assertThat(response.pointToNextLevel()).isEqualTo(100);
        assertThat(response.fields()).containsExactly(new FieldPoint(1L, "백엔드", 0), new FieldPoint(2L, "보안", 0));
        assertThat(response.items()).isEmpty();
    }

    @Test
    @DisplayName("칭호는 가장 많이 받은 분야로 만들고, 분야 목록은 분야 ID 순서로 돌려준다")
    void getVillage_title() {
        village.earn(610);
        given(pointHistoryRepository.sumByField(USER_ID, null))
                .willReturn(List.of(new FieldPoint(2L, "보안", 400), new FieldPoint(1L, "백엔드", 210)));

        VillageResponse response = villageService.getVillage(MEMBER_ID);

        assertThat(response.title()).isEqualTo("보안 주니어");
        assertThat(response.pointToNextLevel()).isEqualTo(890);
        assertThat(response.fields()).extracting(FieldPoint::point).containsExactly(210L, 400L);
    }

    @Test
    @DisplayName("가장 높은 레벨이면 다음 레벨 값이 비어 있다")
    void getVillage_maxLevel() {
        village.earn(3000);

        VillageResponse response = villageService.getVillage(MEMBER_ID);

        assertThat(response.level()).isEqualTo(4);
        assertThat(response.nextLevelPoint()).isNull();
        assertThat(response.pointToNextLevel()).isNull();
    }

    @Test
    @DisplayName("활성 상태가 아닌 회원이면 마을을 만들지도 읽지도 않는다")
    void getVillage_inactive() {
        given(member.getStatus()).willReturn(MemberStatus.INACTIVE);

        assertError(() -> villageService.getVillage(MEMBER_ID), ErrorCode.INACTIVE_MEMBER);
        verifyNoInteractions(villageRepository);
    }

    @Test
    @DisplayName("비공개로 바꿔도 마을 버전은 그대로고, 다시 공개할 수 있다")
    void changePrivate() {
        assertThat(villageService.getVillage(MEMBER_ID).isPrivate()).isFalse();

        VillageResponse response = villageService.changePrivate(MEMBER_ID, true);

        assertThat(response.isPrivate()).isTrue();
        assertThat(response.version()).isEqualTo(VERSION);
        assertThat(villageService.changePrivate(MEMBER_ID, false).isPrivate()).isFalse();
    }

    @Test
    @DisplayName("아이템을 사면 포인트가 줄고 고른 칸에 놓이며 버전이 오른다")
    void buyItem() {
        village.earn(100);

        VillageResponse response = villageService.buyItem(MEMBER_ID, buy(VERSION, 2, 3));

        assertThat(response.balance()).isEqualTo(75);
        assertThat(response.totalPoint()).isEqualTo(100);
        assertThat(response.version()).isEqualTo(VERSION + 1);
        assertThat(villageItems).singleElement().satisfies(villageItem -> {
            assertThat(villageItem.getX()).isEqualTo(2);
            assertThat(villageItem.getY()).isEqualTo(3);
            assertThat(villageItem.getDirection()).isZero();
            assertThat(villageItem.getPricePaid()).isEqualTo(25);
        });
    }

    @Test
    @DisplayName("살 수 없는 요청은 이유에 맞는 오류로 막고 포인트를 쓰지 않는다")
    void buyItem_rejected() {
        village.earn(30);
        placedItem(1L, 0, 0);

        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION - 1, 1, 1)), ErrorCode.VILLAGE_VERSION_CONFLICT);
        assertError(() -> villageService.buyItem(MEMBER_ID, new VillageItemBuyRequest(VERSION, 999L, 1, 1)),
                ErrorCode.ITEM_NOT_FOUND);
        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION, 5, 0)), ErrorCode.VILLAGE_OUT_OF_BOUNDS);
        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION, 0, -1)), ErrorCode.VILLAGE_OUT_OF_BOUNDS);
        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION, 0, 0)), ErrorCode.VILLAGE_POSITION_TAKEN);
        ReflectionTestUtils.setField(village, "balance", 24);
        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION, 1, 1)), ErrorCode.VILLAGE_NOT_ENOUGH_POINT);

        assertThat(village.getBalance()).isEqualTo(24);
        assertThat(village.getVersion()).isEqualTo(VERSION);
        verify(villageItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("빈칸이 없으면 VILLAGE_FULL이고, 보관함에 있는 아이템은 칸으로 세지 않는다")
    void buyItem_full() {
        village.earn(99);
        for (int i = 0; i < 24; i++) {
            placedItem((long) i, i % 5, i / 5);
        }
        placedItem(24L, null, null);

        villageService.buyItem(MEMBER_ID, buy(VERSION, 4, 4));

        assertError(() -> villageService.buyItem(MEMBER_ID, buy(VERSION + 1, 4, 4)), ErrorCode.VILLAGE_FULL);
    }

    @Test
    @DisplayName("두 아이템의 자리를 서로 바꾸고, 보관함에 넣고, 방향을 돌릴 수 있다")
    void saveLayout() {
        VillageItem first = placedItem(1L, 0, 0);
        VillageItem second = placedItem(2L, 1, 0);
        VillageItem third = placedItem(3L, 2, 0);

        VillageResponse response = villageService.saveLayout(MEMBER_ID, layout(
                place(1L, 1, 0, 3), place(2L, 0, 0, 0), place(3L, null, null, 2)));

        assertThat(response.version()).isEqualTo(VERSION + 1);
        assertThat(first.getX()).isEqualTo(1);
        assertThat(first.getDirection()).isEqualTo(3);
        assertThat(second.getX()).isZero();
        assertThat(third.isPlaced()).isFalse();
    }

    @Test
    @DisplayName("하나라도 잘못된 배치는 전부 막고 아무 아이템도 옮기지 않는다")
    void saveLayout_rejected() {
        VillageItem first = placedItem(1L, 0, 0);
        placedItem(2L, 1, 0);
        VillagePlacementRequest moved = place(1L, 4, 4, 1);

        assertError(() -> villageService.saveLayout(MEMBER_ID,
                new VillageLayoutRequest(VERSION + 1, List.of(moved, place(2L, 1, 0, 0)))),
                ErrorCode.VILLAGE_VERSION_CONFLICT);
        // 빠뜨린 아이템, 남의 아이템, 두 번 적힌 아이템
        assertLayoutError(ErrorCode.VILLAGE_ITEM_MISMATCH, moved);
        assertLayoutError(ErrorCode.VILLAGE_ITEM_MISMATCH, moved, place(9L, 1, 0, 0));
        assertLayoutError(ErrorCode.VILLAGE_ITEM_MISMATCH, moved, place(2L, 1, 0, 0), place(2L, 2, 0, 0));
        assertLayoutError(ErrorCode.VILLAGE_INVALID_DIRECTION, moved, place(2L, 1, 0, 4));
        assertLayoutError(ErrorCode.VILLAGE_INVALID_DIRECTION, moved, place(2L, null, null, -1));
        assertLayoutError(ErrorCode.INVALID_INPUT, moved, place(2L, 1, null, 0));
        assertLayoutError(ErrorCode.VILLAGE_OUT_OF_BOUNDS, moved, place(2L, 0, 5, 0));
        assertLayoutError(ErrorCode.VILLAGE_POSITION_TAKEN, moved, place(2L, 4, 4, 0));

        assertThat(first.getX()).isZero();
        assertThat(village.getVersion()).isEqualTo(VERSION);
    }

    @Test
    @DisplayName("쪽 번호와 크기를 보내지 않으면 첫 쪽 20개를 조회한다")
    void getPointHistory_default() {
        given(pointHistoryRepository.findRecords(USER_ID, PageRequest.of(0, 20))).willReturn(Page.empty());

        PointHistoryResponse response = villageService.getPointHistory(MEMBER_ID, new PointHistoryRequest(null, null));

        assertThat(response.content()).isEmpty();
        assertThat(response.size()).isEqualTo(20);
    }

    private VillageItem placedItem(Long villageItemId, Integer x, Integer y) {
        VillageItem villageItem = VillageItem.builder().village(village).item(item).x(x).y(y).build();
        ReflectionTestUtils.setField(villageItem, "villageItemId", villageItemId);
        villageItems.add(villageItem);
        return villageItem;
    }

    private Field field(Long fieldId, String fieldName) {
        Field field = Field.builder().fieldName(fieldName).build();
        ReflectionTestUtils.setField(field, "fieldId", fieldId);
        return field;
    }

    private VillageItemBuyRequest buy(int version, int x, int y) {
        return new VillageItemBuyRequest(version, ITEM_ID, x, y);
    }

    private VillagePlacementRequest place(Long villageItemId, Integer x, Integer y, int direction) {
        return new VillagePlacementRequest(villageItemId, x, y, direction);
    }

    private VillageLayoutRequest layout(VillagePlacementRequest... placements) {
        return new VillageLayoutRequest(VERSION, List.of(placements));
    }

    private void assertLayoutError(ErrorCode errorCode, VillagePlacementRequest... placements) {
        assertError(() -> villageService.saveLayout(MEMBER_ID, layout(placements)), errorCode);
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
