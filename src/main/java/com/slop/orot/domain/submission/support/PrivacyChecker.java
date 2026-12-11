package com.slop.orot.domain.submission.support;

import com.slop.orot.domain.submission.dto.PrivacyCheckResponse;
import com.slop.orot.domain.submission.dto.PrivacyCheckResponse.Detection;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// [SUB-002] 정규식으로 잡을 수 있는 이메일·휴대폰 번호만 검사한다.
// NAME, SCHOOL은 정규식으로 잡기 어려워 infra/ai로 LLM 검사를 붙일 때 추가한다.
@Component
public class PrivacyChecker {

    private static final Pattern EMAIL =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    // 010-1234-5678, 010 1234 5678, 01012345678. 앞뒤가 숫자면 다른 숫자의 일부라 제외한다.
    private static final Pattern PHONE =
            Pattern.compile("(?<!\\d)01[016789][-.\\s]?\\d{3,4}[-.\\s]?\\d{4}(?!\\d)");

    public PrivacyCheckResponse check(String content, String aiUsage) {
        List<Detection> detected = new ArrayList<>();
        detect("content", content, detected);
        detect("aiUsage", aiUsage, detected);
        return PrivacyCheckResponse.of(detected);
    }

    private void detect(String field, String text, List<Detection> detected) {
        if (text == null || text.isBlank()) {
            return;
        }
        find(PrivacyType.EMAIL, EMAIL, field, text, detected);
        find(PrivacyType.PHONE, PHONE, field, text, detected);
    }

    private void find(PrivacyType type, Pattern pattern, String field, String text, List<Detection> detected) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            detected.add(new Detection(type, field, mask(matcher.group()), matcher.start()));
        }
    }

    // 앞 두 글자만 남기고 나머지는 *로 가린다. 예: ab************
    private String mask(String value) {
        int visible = Math.min(2, value.length());
        return value.substring(0, visible) + "*".repeat(value.length() - visible);
    }
}
