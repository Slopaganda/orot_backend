package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.support.PrivacyType;

import java.util.List;

// [SUB-002] 검출된 원문은 내려주지 않고 마스킹한 값만 준다. 응답·로그에 개인정보가 남지 않게 한다.
public record PrivacyCheckResponse(
        boolean safe,
        List<Detection> detected
) {
    public record Detection(PrivacyType type, String masked) {
    }

    public static PrivacyCheckResponse of(List<Detection> detected) {
        return new PrivacyCheckResponse(detected.isEmpty(), detected);
    }
}