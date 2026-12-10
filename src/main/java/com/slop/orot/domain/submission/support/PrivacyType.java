package com.slop.orot.domain.submission.support;

// [SUB-002] 지금은 정규식으로 잡는 두 가지만. NAME, SCHOOL은 infra/ai가 생긴 뒤 추가한다.
public enum PrivacyType {
    EMAIL,
    PHONE
}