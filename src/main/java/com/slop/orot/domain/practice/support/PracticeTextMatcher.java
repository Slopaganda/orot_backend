package com.slop.orot.domain.practice.support;

import java.util.regex.Pattern;

/**
 * LLM이 쓴 값이나 인용이 다른 글에 실제로 있는지 확인한다.
 * 채점에서는 답안과, 문제 생성에서는 문제 자료와 대조할 때 쓴다.
 * */
public final class PracticeTextMatcher {

    private static final Pattern DIGIT_GROUPING_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    // 숫자 하나를 잇는 기호: 자릿수 쉼표와 소수점
    private static final String NUMBER_SEPARATORS = ",.";
    // 숫자 덩어리를 잇는 기호: 시각(14:02:05), 날짜(2026-03-12, 11/12), 범위(10~20)까지
    private static final String CHUNK_SEPARATORS = ",.:/-~";

    private PracticeTextMatcher() {
    }

    /**
     * 인용이 글에 그대로 있는지 본다. 공백과 줄바꿈 개수는 달라도 같은 글로 본다.
     *
     * @param quote 찾을 인용
     * @param text 찾을 곳
     * @return 인용이 있으면 true, 인용이 비었으면 false
     * */
    public static boolean containsQuote(String quote, String text) {
        if (quote == null || quote.isBlank() || text == null) {
            return false;
        }

        return normalize(text).contains(normalize(quote));
    }

    /**
     * 값이 글에 있는지 본다. 자릿수 쉼표는 있어도 없어도 같은 값으로 보고(1,180과 1180),
     * 값이 더 긴 숫자의 일부로만 들어 있으면(3200ms를 찾는데 13200ms, 200을 찾는데 3,200) 없는 것으로 본다.
     *
     * @param value 찾을 값
     * @param text 찾을 곳
     * @return 값이 있으면 true, 값이 비었으면 false
     * */
    public static boolean containsValue(String value, String text) {
        return containsValue(value, text, NUMBER_SEPARATORS);
    }

    /**
     * 값이 글에 덩어리째로 있는지 본다. containsValue보다 엄격해서, 문제 자료에 정답 값이 그대로 적혀 있는지 볼 때 쓴다.
     * 값이 더 긴 시각이나 날짜의 일부로만 들어 있으면(14:02를 찾는데 14:02:05, 12를 찾는데 2026-03-12) 없는 것으로 본다.
     * 뒤에 붙은 %나 단위는 따지지 않는다. 정답 값에는 단위를 붙이지 않으므로 자료의 "37%"에서 "37"을 찾는 것이 정상이다.
     * 채점은 답안을 쓰는 방식을 너그럽게 봐야 하므로 이 메서드를 쓰지 않는다.
     *
     * @param value 찾을 값
     * @param text 찾을 곳
     * @return 값이 덩어리째로 있으면 true, 값이 비었으면 false
     * */
    public static boolean containsWholeValue(String value, String text) {
        return containsValue(value, text, CHUNK_SEPARATORS);
    }

    private static boolean containsValue(String value, String text, String separators) {
        if (value == null || value.isBlank() || text == null) {
            return false;
        }

        String target = removeDigitGrouping(normalize(value));
        String source = removeDigitGrouping(normalize(text));

        int start = source.indexOf(target);
        while (start >= 0) {
            if (!isPartOfLongerNumber(source, start, start + target.length(), separators)) {
                return true;
            }
            start = source.indexOf(target, start + 1);
        }

        return false;
    }

    // 찾은 자리의 숫자가 앞이나 뒤로 더 이어지는지 본다. 숫자 사이에 낀 기호(separators)도 이어진 것으로 본다.
    private static boolean isPartOfLongerNumber(String text, int start, int end, String separators) {
        boolean continuesBefore = Character.isDigit(text.charAt(start))
                && (isDigitAt(text, start - 1)
                || (isSeparatorAt(text, start - 1, separators) && isDigitAt(text, start - 2)));

        boolean continuesAfter = Character.isDigit(text.charAt(end - 1))
                && (isDigitAt(text, end)
                || (isSeparatorAt(text, end, separators) && isDigitAt(text, end + 1)));

        return continuesBefore || continuesAfter;
    }

    private static boolean isDigitAt(String text, int index) {
        return index >= 0 && index < text.length() && Character.isDigit(text.charAt(index));
    }

    private static boolean isSeparatorAt(String text, int index, String separators) {
        return index >= 0 && index < text.length() && separators.indexOf(text.charAt(index)) >= 0;
    }

    private static String removeDigitGrouping(String text) {
        return DIGIT_GROUPING_COMMA.matcher(text).replaceAll("");
    }

    // LLM이 옮겨 적으면서 줄바꿈과 띄어쓰기 개수를 바꾸는 경우가 있어 공백은 하나로 맞춰 비교한다.
    private static String normalize(String text) {
        return WHITESPACE.matcher(text.strip()).replaceAll(" ");
    }
}
