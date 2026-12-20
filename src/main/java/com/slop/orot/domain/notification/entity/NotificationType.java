package com.slop.orot.domain.notification.entity;

// EVALUATION_FAILED는 기준 미달(SubmissionStatus.FAILED)이다. 평가 오류(EvaluationStatus.FAILED)는 알리지 않는다.
public enum NotificationType {
    EVALUATION_PASSED, EVALUATION_FAILED
}
