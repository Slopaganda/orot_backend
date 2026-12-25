package com.slop.orot.domain.village.service;

import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.VillageItemResponse;
import com.slop.orot.domain.village.dto.VillageVisitResponse;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageItem;
import com.slop.orot.domain.village.entity.VillageLevel;
import com.slop.orot.domain.village.repository.PointHistoryRepository;
import com.slop.orot.domain.village.repository.VillageItemRepository;
import com.slop.orot.domain.village.repository.VillageRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VillageVisitService {

    private final VillageRepository villageRepository;
    private final VillageItemRepository villageItemRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final UserRepository userRepository;

    /**
     * 닉네임으로 다른 회원의 마을을 구경한다.
     * 탈퇴하거나 정지된 회원은 없는 닉네임과 똑같이 답한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param nickname 찾아갈 회원의 닉네임
     * @return 닉네임, 레벨, 칭호, 땅 크기, 놓인 아이템이 담긴 마을
     * @throws BusinessException 없는 닉네임이거나, 아직 마을이 없거나, 비공개 마을일 때
     */
    @Transactional(readOnly = true)
    public VillageVisitResponse visitByNickname(Long memberId, String nickname) {
        User visitor = findActiveUser(memberId);

        User owner = userRepository.findByNickname(removeNul(nickname))
                .filter(user -> user.getMember().getStatus() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(ErrorCode.VILLAGE_OWNER_NOT_FOUND));
        Village village = villageRepository.findByUser_UserId(owner.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.VILLAGE_NOT_FOUND));

        // 비공개 마을은 주인만 볼 수 있다
        if (village.isPrivate() && !owner.getUserId().equals(visitor.getUserId())) {
            throw new BusinessException(ErrorCode.VILLAGE_PRIVATE);
        }

        return toResponse(village);
    }

    /**
     * 무작위로 고른 다른 회원의 마을을 구경한다.
     * 아이템을 하나라도 놓은 공개 마을만 고르고, 갈 곳이 더 있으면 지금 보는 마을은 다시 고르지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param current 지금 구경 중인 마을의 닉네임, 없으면 null
     * @return 닉네임, 레벨, 칭호, 땅 크기, 놓인 아이템이 담긴 마을
     * @throws BusinessException 구경할 마을이 하나도 없을 때
     */
    @Transactional(readOnly = true)
    public VillageVisitResponse visitRandom(Long memberId, String current) {
        User visitor = findActiveUser(memberId);

        return villageRepository.findRandomToVisit(visitor.getUserId(), current == null ? "" : removeNul(current))
                .map(this::toResponse)
                .orElseThrow(() -> new BusinessException(ErrorCode.VILLAGE_NOT_FOUND));
    }

    // PostgreSQL은 NUL 문자가 든 값을 받지 않아 찾기 전에 뺀다.
    private String removeNul(String nickname) {
        return nickname.replace("\u0000", "");
    }

    // 탈퇴하거나 정지된 회원도 Access Token이 끝날 때까지는 요청을 보낼 수 있어 상태를 확인한다.
    private User findActiveUser(Long memberId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        if (user.getMember().getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        return user;
    }

    private VillageVisitResponse toResponse(Village village) {
        VillageLevel level = VillageLevel.of(village.getTotalPoint());

        // 가장 많이 받은 분야가 맨 앞에 온다. 포인트를 받은 적이 없으면 칭호도 없다
        List<FieldPoint> earnedFields = pointHistoryRepository.sumByField(village.getUser().getUserId(), null);
        String title = earnedFields.isEmpty() ? null : level.titleOf(earnedFields.getFirst().fieldName());

        return new VillageVisitResponse(
                village.getUser().getNickname(),
                level.getNumber(),
                title,
                level.getLandSize(),
                // 어느 분야에서 많이 받았는지 드러나지 않게 분야 ID 순서로 담는다
                earnedFields.stream()
                        .sorted(Comparator.comparing(FieldPoint::fieldId))
                        .map(FieldPoint::fieldName)
                        .toList(),
                villageItemRepository.findAllWithItem(village).stream()
                        .filter(VillageItem::isPlaced)
                        .map(VillageItemResponse::from)
                        .toList());
    }
}
