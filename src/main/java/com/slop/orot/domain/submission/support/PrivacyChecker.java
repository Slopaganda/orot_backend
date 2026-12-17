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
        findEmails(field, text, detected);
        find(PrivacyType.PHONE, PHONE, field, text, detected);
    }

    private void find(PrivacyType type, Pattern pattern, String field, String text, List<Detection> detected) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            detected.add(new Detection(type, field, mask(matcher.group()), matcher.start()));
        }
    }

    // 이메일은 @ 주변의 후보 구간에만 정규식을 적용한다.
    // 본문 전체에 find()를 돌리면 @가 없는 긴 영문·숫자 구간에서 시작 위치마다 끝까지 다시 읽어 O(N^2)가 될 수 있다.
    // 후보 구간: @ 앞쪽으로 로컬 파트 문자가 이어지는 곳(직전 검출의 끝은 넘지 않음)부터 @ 뒤쪽으로 도메인 문자가 이어지는 곳까지.
    // 로컬·도메인 문자에 @가 없으므로 구간마다 @는 하나이고, 각 문자는 앞뒤로 한 번씩만 읽는다.
    // 매칭은 구간 시작에서만 시도(lookingAt)한다. 도메인 쪽 성공 여부는 시작 위치와 무관해서,
    // 구간 시작에서 실패하면 그 @로는 어떤 위치에서도 매칭되지 않는다. 그래서 검출 결과와 시작 위치는 전체 find()와 같다.
    private void findEmails(String field, String text, List<Detection> detected) {
        Matcher matcher = EMAIL.matcher(text);
        int lastEnd = 0;
        int at = text.indexOf('@');
        while (at >= 0) {
            int start = at;
            while (start > lastEnd && isEmailLocalChar(text.charAt(start - 1))) {
                start--;
            }
            int end = at + 1;
            while (end < text.length() && isEmailDomainChar(text.charAt(end))) {
                end++;
            }
            if (start < at) {
                matcher.region(start, end);
                if (matcher.lookingAt()) {
                    detected.add(new Detection(PrivacyType.EMAIL, field, mask(matcher.group()), matcher.start()));
                    lastEnd = matcher.end();
                }
            }
            at = text.indexOf('@', at + 1);
        }
    }

    // EMAIL 정규식의 로컬 파트 문자 [A-Za-z0-9._%+-]
    private boolean isEmailLocalChar(char c) {
        return isEmailDomainChar(c) || c == '_' || c == '%' || c == '+';
    }

    // EMAIL 정규식의 도메인 문자 [A-Za-z0-9.-]
    private boolean isEmailDomainChar(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-';
    }

    // 앞 두 글자만 남기고 나머지는 *로 가린다. 예: ab************
    private String mask(String value) {
        int visible = Math.min(2, value.length());
        return value.substring(0, visible) + "*".repeat(value.length() - visible);
    }
}
