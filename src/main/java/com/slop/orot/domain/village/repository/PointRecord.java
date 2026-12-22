package com.slop.orot.domain.village.repository;

import java.time.LocalDateTime;

// 포인트를 받거나 쓴 기록 하나. 받은 기록이면 아이템 값이, 쓴 기록이면 문제 값이 null이다.
public interface PointRecord {

    String getType();

    int getPoint();

    LocalDateTime getOccurredAt();

    Long getPracticeProblemId();

    String getProblemTitle();

    String getFieldName();

    Long getVillageItemId();

    String getItemName();
}
