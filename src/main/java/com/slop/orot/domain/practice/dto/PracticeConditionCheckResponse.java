package com.slop.orot.domain.practice.dto;

import java.util.List;

// conditionReason은 이 조건을 왜 확인하는지 적은 설명. 아직 쓰지 않은 조건이면 null
public record PracticeConditionCheckResponse(int no, String condition, String conditionReason, boolean met,
                                             List<String> evidence) { }
