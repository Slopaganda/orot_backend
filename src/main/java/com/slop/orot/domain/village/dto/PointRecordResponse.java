package com.slop.orot.domain.village.dto;

import com.slop.orot.domain.village.repository.PointRecord;

import java.time.LocalDateTime;

/**
 * 포인트 내역 한 줄. type이 EARN이면 받은 것, SPEND면 쓴 것이고 point는 늘 양수다.
 */
public record PointRecordResponse(
        String type,
        int point,
        LocalDateTime occurredAt,
        Long practiceProblemId,
        String problemTitle,
        String fieldName,
        Long villageItemId,
        String itemName
) {

    public static PointRecordResponse from(PointRecord pointRecord) {
        return new PointRecordResponse(
                pointRecord.getType(),
                pointRecord.getPoint(),
                pointRecord.getOccurredAt(),
                pointRecord.getPracticeProblemId(),
                pointRecord.getProblemTitle(),
                pointRecord.getFieldName(),
                pointRecord.getVillageItemId(),
                pointRecord.getItemName());
    }
}
