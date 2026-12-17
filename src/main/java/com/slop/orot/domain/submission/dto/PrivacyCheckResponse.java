package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.support.PrivacyType;

import java.util.List;

// [SUB-002] 검출된 원문은 내려주지 않고 마스킹한 값(excerpt)만 준다. 응답·로그에 개인정보가 남지 않게 한다.
// field: 검출된 곳이 본문(content)인지 AI 사용 내역(aiUsage)인지. position: 그 필드 안에서의 시작 위치(0부터)
public record PrivacyCheckResponse(
        boolean safe,
        List<Detection> detected
) {
    public record Detection(PrivacyType type, String field, String excerpt, int position) {
    }

    public static PrivacyCheckResponse of(List<Detection> detected) {
        return new PrivacyCheckResponse(detected.isEmpty(), detected);
    }
}
