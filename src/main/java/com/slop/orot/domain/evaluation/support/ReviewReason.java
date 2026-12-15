package com.slop.orot.domain.evaluation.support;

// [EVAL-002] 1차 검토 결과. OK가 아니면 평가하지 않는다.
public enum ReviewReason {
    EMPTY, OFF_TOPIC, INAPPROPRIATE, INJECTION, OK
}
