package com.slop.orot.domain.village.service;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.VillageItemResponse;
import com.slop.orot.domain.village.dto.VillageVisitResponse;
import com.slop.orot.domain.village.entity.Item;
import com.slop.orot.domain.village.entity.ItemTab;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageItem;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class VillageVisitServiceTest {

    private static final Long VISITOR_MEMBER_ID = 10L;
    private static final Long OWNER_MEMBER_ID = 20L;
    private static final Long VISITOR_ID = 3L;
    private static final Long OWNER_ID = 4L;
    private static final String OWNER_NICKNAME = "이웃";

    @Mock
    private VillageRepository villageRepository;
    @Mock
    private VillageItemRepository villageItemRepository;
    @Mock
    private PointHistoryRepository pointHistoryRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private VillageVisitService villageVisitService;

    private Member visitorMember;
    private Member ownerMember;
    private Village village;

    @BeforeEach
    void setUp() {
        visitorMember = mock(Member.class);
        ownerMember = mock(Member.class);
        User visitor = user(visitorMember, VISITOR_ID, "범수");
        User owner = user(ownerMember, OWNER_ID, OWNER_NICKNAME);
        village = Village.builder().user(owner).build();

        lenient().when(visitorMember.getStatus()).thenReturn(MemberStatus.ACTIVE);
        lenient().when(ownerMember.getStatus()).thenReturn(MemberStatus.ACTIVE);
        lenient().when(userRepository.findByMember_MemberId(VISITOR_MEMBER_ID)).thenReturn(Optional.of(visitor));
        lenient().when(userRepository.findByMember_MemberId(OWNER_MEMBER_ID)).thenReturn(Optional.of(owner));
        lenient().when(userRepository.findByNickname(OWNER_NICKNAME)).thenReturn(Optional.of(owner));
        lenient().when(villageRepository.findByUser_UserId(OWNER_ID)).thenReturn(Optional.of(village));
    }

    @Test
    @DisplayName("닉네임으로 가면 놓인 아이템만 보이고, 분야는 포인트 순서가 아니라 분야 ID 순서다")
    void visitByNickname() {
        village.earn(610);
        given(pointHistoryRepository.sumByField(OWNER_ID, null))
                .willReturn(List.of(new FieldPoint(2L, "보안", 400), new FieldPoint(1L, "백엔드", 210)));
        given(villageItemRepository.findAllWithItem(village)).willReturn(List.of(item(1, 2), item(null, null)));

        VillageVisitResponse response = villageVisitService.visitByNickname(VISITOR_MEMBER_ID, OWNER_NICKNAME);

        assertThat(response.nickname()).isEqualTo(OWNER_NICKNAME);
        assertThat(response.level()).isEqualTo(2);
        assertThat(response.title()).isEqualTo("보안 주니어");
        assertThat(response.landSize()).isEqualTo(7);
        assertThat(response.fieldNames()).containsExactly("백엔드", "보안");
        assertThat(response.items()).singleElement().extracting(VillageItemResponse::x).isEqualTo(1);
    }

    @Test
    @DisplayName("없는 닉네임과 활성 상태가 아닌 회원의 닉네임은 똑같이 답한다")
    void visitByNickname_noOwner() {
        assertError(() -> villageVisitService.visitByNickname(VISITOR_MEMBER_ID, "없는사람"),
                ErrorCode.VILLAGE_OWNER_NOT_FOUND);

        given(ownerMember.getStatus()).willReturn(MemberStatus.INACTIVE);
        assertError(() -> villageVisitService.visitByNickname(VISITOR_MEMBER_ID, OWNER_NICKNAME),
                ErrorCode.VILLAGE_OWNER_NOT_FOUND);
    }

    @Test
    @DisplayName("아직 마을이 없는 회원이면 갈 수 없다")
    void visitByNickname_noVillage() {
        given(villageRepository.findByUser_UserId(OWNER_ID)).willReturn(Optional.empty());

        assertError(() -> villageVisitService.visitByNickname(VISITOR_MEMBER_ID, OWNER_NICKNAME),
                ErrorCode.VILLAGE_NOT_FOUND);
    }

    @Test
    @DisplayName("비공개 마을은 다른 회원은 갈 수 없고 주인은 볼 수 있다")
    void visitByNickname_private() {
        village.changePrivate(true);

        assertError(() -> villageVisitService.visitByNickname(VISITOR_MEMBER_ID, OWNER_NICKNAME),
                ErrorCode.VILLAGE_PRIVATE);
        assertThat(villageVisitService.visitByNickname(OWNER_MEMBER_ID, OWNER_NICKNAME).nickname())
                .isEqualTo(OWNER_NICKNAME);
    }

    @Test
    @DisplayName("무작위로 고른 마을을 돌려주고, 갈 곳이 없으면 알려 준다")
    void visitRandom() {
        given(villageRepository.findRandomToVisit(VISITOR_ID, "")).willReturn(Optional.of(village));
        given(villageRepository.findRandomToVisit(VISITOR_ID, OWNER_NICKNAME)).willReturn(Optional.empty());

        assertThat(villageVisitService.visitRandom(VISITOR_MEMBER_ID, null).nickname()).isEqualTo(OWNER_NICKNAME);
        assertError(() -> villageVisitService.visitRandom(VISITOR_MEMBER_ID, OWNER_NICKNAME),
                ErrorCode.VILLAGE_NOT_FOUND);
    }

    @Test
    @DisplayName("닉네임에 섞인 NUL 문자는 빼고 찾는다")
    void visit_nul() {
        given(villageRepository.findRandomToVisit(VISITOR_ID, OWNER_NICKNAME)).willReturn(Optional.of(village));

        assertThat(villageVisitService.visitByNickname(VISITOR_MEMBER_ID, "이\u0000웃").nickname())
                .isEqualTo(OWNER_NICKNAME);
        assertThat(villageVisitService.visitRandom(VISITOR_MEMBER_ID, "이웃\u0000").nickname())
                .isEqualTo(OWNER_NICKNAME);
        assertError(() -> villageVisitService.visitByNickname(VISITOR_MEMBER_ID, "\u0000"),
                ErrorCode.VILLAGE_OWNER_NOT_FOUND);
    }

    @Test
    @DisplayName("활성 상태가 아닌 회원은 구경할 수 없다")
    void visit_inactive() {
        given(visitorMember.getStatus()).willReturn(MemberStatus.INACTIVE);

        assertError(() -> villageVisitService.visitRandom(VISITOR_MEMBER_ID, null), ErrorCode.INACTIVE_MEMBER);
        verifyNoInteractions(villageRepository);
    }

    private User user(Member member, Long userId, String nickname) {
        User user = User.builder().member(member).nickname(nickname).build();
        ReflectionTestUtils.setField(user, "userId", userId);
        return user;
    }

    private VillageItem item(Integer x, Integer y) {
        Item item = Item.builder().tab(ItemTab.SHOP).name("카페").description("설명").price(25).modelName("cafe").build();
        return VillageItem.builder().village(village).item(item).x(x).y(y).build();
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}
