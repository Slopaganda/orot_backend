package com.slop.orot.domain.village.service;

import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.dto.PointHistoryRequest;
import com.slop.orot.domain.village.dto.PointHistoryResponse;
import com.slop.orot.domain.village.dto.PointRecordResponse;
import com.slop.orot.domain.village.dto.VillageItemBuyRequest;
import com.slop.orot.domain.village.dto.VillageItemResponse;
import com.slop.orot.domain.village.dto.VillageLayoutRequest;
import com.slop.orot.domain.village.dto.VillagePlacementRequest;
import com.slop.orot.domain.village.dto.VillageResponse;
import com.slop.orot.domain.village.entity.Item;
import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageItem;
import com.slop.orot.domain.village.entity.VillageLevel;
import com.slop.orot.domain.village.repository.ItemRepository;
import com.slop.orot.domain.village.repository.PointHistoryRepository;
import com.slop.orot.domain.village.repository.PointRecord;
import com.slop.orot.domain.village.repository.VillageItemRepository;
import com.slop.orot.domain.village.repository.VillageRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VillageService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_DIRECTION = 3;

    private final VillageRepository villageRepository;
    private final VillageItemRepository villageItemRepository;
    private final ItemRepository itemRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final FieldRepository fieldRepository;
    private final UserRepository userRepository;

    /**
     * [GAME-011] 내 마을을 조회한다.
     * 마을이 아직 없으면 빈 마을을 만들어 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 레벨, 칭호, 포인트, 땅 크기, 분야별 포인트, 아이템이 담긴 마을
     * @throws BusinessException 참여자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional
    public VillageResponse getVillage(Long memberId) {
        // 읽는 도중에 구매나 배치 저장이 끼어들면 버전과 아이템이 어긋나므로 조회할 때도 잠근다
        Village village = lockVillage(memberId);

        return toResponse(village, villageItemRepository.findAllWithItem(village));
    }

    /**
     * [GAME-007] 아이템을 사서 고른 칸에 바로 놓는다.
     * 가격은 요청으로 받지 않고 상점에서 찾는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 화면이 보고 있던 마을 버전, 살 아이템, 놓을 칸
     * @return 아이템이 놓인 마을
     * @throws BusinessException 버전이 다르거나, 없는 아이템이거나, 놓을 수 없는 칸이거나, 포인트가 모자랄 때
     */
    @Transactional
    public VillageResponse buyItem(Long memberId, VillageItemBuyRequest request) {
        // 마을을 잠그고, 화면이 최신 마을을 보고 있었는지 확인
        Village village = lockVillage(memberId);
        validateVersion(village, request.version());

        Item item = itemRepository.findById(request.itemId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));

        // 고른 칸에 놓을 수 있는지 확인
        List<VillageItem> villageItems = villageItemRepository.findAllWithItem(village);
        validateCell(village, villageItems, new Cell(request.x(), request.y()));

        // 포인트가 충분한지 확인
        if (village.getBalance() < item.getPrice()) {
            throw new BusinessException(ErrorCode.VILLAGE_NOT_ENOUGH_POINT);
        }

        // 값을 내고 아이템을 놓은 뒤 버전을 올린다
        village.pay(item.getPrice());
        village.increaseVersion();
        villageItemRepository.save(VillageItem.builder()
                .village(village)
                .item(item)
                .x(request.x())
                .y(request.y())
                .build());

        return toResponse(village, villageItemRepository.findAllWithItem(village));
    }

    /**
     * [GAME-008, 009] 내 아이템의 자리와 방향을 한 번에 저장한다.
     * 하나라도 잘못됐으면 아무것도 저장하지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 화면이 보고 있던 마을 버전, 보관함까지 포함한 내 아이템 전체의 자리와 방향
     * @return 배치가 바뀐 마을
     * @throws BusinessException 버전이 다르거나, 내 아이템 전체와 맞지 않거나, 방향이나 자리가 잘못됐을 때
     */
    @Transactional
    public VillageResponse saveLayout(Long memberId, VillageLayoutRequest request) {
        // 마을을 잠그고, 화면이 최신 마을을 보고 있었는지 확인
        Village village = lockVillage(memberId);
        validateVersion(village, request.version());

        // 보낸 목록이 내 아이템 전체와 정확히 같은지 확인
        List<VillageItem> villageItems = villageItemRepository.findAllWithItem(village);
        Map<Long, VillageItem> villageItemsById = villageItems.stream()
                .collect(Collectors.toMap(VillageItem::getVillageItemId, Function.identity()));
        validateSameItems(villageItemsById.keySet(), request.items());

        // 방향과 자리를 모두 확인한 뒤에 바꾼다
        validatePlacements(village, request.items());
        request.items().forEach(placement -> villageItemsById.get(placement.villageItemId())
                .place(placement.x(), placement.y(), placement.direction()));
        village.increaseVersion();

        return toResponse(village, villageItems);
    }

    /**
     * 내 마을을 비공개로 하거나 다시 공개한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param isPrivate 비공개 여부
     * @return 설정이 바뀐 마을
     * @throws BusinessException 참여자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional
    public VillageResponse changePrivate(Long memberId, boolean isPrivate) {
        Village village = lockVillage(memberId);
        village.changePrivate(isPrivate);

        return toResponse(village, villageItemRepository.findAllWithItem(village));
    }

    /**
     * [GAME-005] 받은 포인트와 쓴 포인트를 최신순으로 한 페이지 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 페이지 번호와 크기, 비어 있으면 0쪽 20개
     * @return 포인트 내역과 페이지 정보
     * @throws BusinessException 참여자가 아니거나 활성 상태가 아닐 때
     */
    @Transactional(readOnly = true)
    public PointHistoryResponse getPointHistory(Long memberId, PointHistoryRequest request) {
        User user = findActiveUser(memberId);

        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();
        Page<PointRecord> records = pointHistoryRepository.findRecords(user.getUserId(), PageRequest.of(page, size));

        return new PointHistoryResponse(
                records.getContent().stream().map(PointRecordResponse::from).toList(),
                page,
                size,
                records.getTotalElements(),
                records.getTotalPages());
    }

    private Village lockVillage(Long memberId) {
        return villageRepository.getOrCreateForUpdate(findActiveUser(memberId).getUserId());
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

    // [GAME-010] 화면이 옛 마을을 보고 보낸 요청이면 막는다.
    private void validateVersion(Village village, int version) {
        if (village.getVersion() != version) {
            throw new BusinessException(ErrorCode.VILLAGE_VERSION_CONFLICT);
        }
    }

    // 새 아이템을 놓을 칸을 확인한다. 보관함에 있는 아이템은 칸을 차지하지 않는다.
    private void validateCell(Village village, List<VillageItem> villageItems, Cell cell) {
        int landSize = VillageLevel.of(village.getTotalPoint()).getLandSize();
        Set<Cell> usedCells = villageItems.stream()
                .filter(VillageItem::isPlaced)
                .map(villageItem -> new Cell(villageItem.getX(), villageItem.getY()))
                .collect(Collectors.toSet());

        if (usedCells.size() >= landSize * landSize) {
            throw new BusinessException(ErrorCode.VILLAGE_FULL);
        }
        if (!cell.isInside(landSize)) {
            throw new BusinessException(ErrorCode.VILLAGE_OUT_OF_BOUNDS);
        }
        if (usedCells.contains(cell)) {
            throw new BusinessException(ErrorCode.VILLAGE_POSITION_TAKEN);
        }
    }

    // 빠진 아이템, 남의 아이템, 두 번 적힌 아이템이 있으면 막는다.
    private void validateSameItems(Set<Long> myItemIds, List<VillagePlacementRequest> placements) {
        Set<Long> requestedIds = placements.stream()
                .map(VillagePlacementRequest::villageItemId)
                .collect(Collectors.toSet());

        if (placements.size() != requestedIds.size() || !requestedIds.equals(myItemIds)) {
            throw new BusinessException(ErrorCode.VILLAGE_ITEM_MISMATCH);
        }
    }

    private void validatePlacements(Village village, List<VillagePlacementRequest> placements) {
        int landSize = VillageLevel.of(village.getTotalPoint()).getLandSize();
        Set<Cell> usedCells = new HashSet<>();

        for (VillagePlacementRequest placement : placements) {
            if (placement.direction() < 0 || placement.direction() > MAX_DIRECTION) {
                throw new BusinessException(ErrorCode.VILLAGE_INVALID_DIRECTION);
            }

            // x, y가 모두 null이면 보관함에 넣는 것이고, 하나만 null이면 잘못된 요청이다
            if (placement.x() == null && placement.y() == null) {
                continue;
            }
            if (placement.x() == null || placement.y() == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }

            Cell cell = new Cell(placement.x(), placement.y());
            if (!cell.isInside(landSize)) {
                throw new BusinessException(ErrorCode.VILLAGE_OUT_OF_BOUNDS);
            }
            if (!usedCells.add(cell)) {
                throw new BusinessException(ErrorCode.VILLAGE_POSITION_TAKEN);
            }
        }
    }

    private VillageResponse toResponse(Village village, List<VillageItem> villageItems) {
        VillageLevel level = VillageLevel.of(village.getTotalPoint());
        VillageLevel nextLevel = level.next();

        // 가장 많이 받은 분야가 맨 앞에 온다. 포인트를 받은 적이 없으면 칭호도 없다
        List<FieldPoint> earnedFields = pointHistoryRepository.sumByField(village.getUser().getUserId(), null);
        String title = earnedFields.isEmpty() ? null : level.titleOf(earnedFields.getFirst().fieldName());

        return new VillageResponse(
                village.getVersion(),
                level.getNumber(),
                title,
                village.getTotalPoint(),
                nextLevel == null ? null : nextLevel.getRequiredPoint(),
                nextLevel == null ? null : nextLevel.getRequiredPoint() - village.getTotalPoint(),
                village.getBalance(),
                level.getLandSize(),
                village.isPrivate(),
                toFieldResponses(earnedFields),
                villageItems.stream().map(VillageItemResponse::from).toList());
    }

    // 아직 포인트를 받지 못한 분야도 0점으로 함께 돌려준다.
    private List<FieldPoint> toFieldResponses(List<FieldPoint> earnedFields) {
        Map<Long, Long> pointByFieldId = earnedFields.stream()
                .collect(Collectors.toMap(FieldPoint::fieldId, FieldPoint::point));

        return fieldRepository.findAll(Sort.by("fieldId")).stream()
                .map(field -> new FieldPoint(
                        field.getFieldId(),
                        field.getFieldName(),
                        pointByFieldId.getOrDefault(field.getFieldId(), 0L)))
                .toList();
    }

    // 땅의 칸 하나. 왼쪽 위가 (0, 0)이다.
    private record Cell(int x, int y) {

        private boolean isInside(int landSize) {
            return x >= 0 && x < landSize && y >= 0 && y < landSize;
        }
    }
}
