package com.slop.orot.domain.practice.support;

import java.util.regex.Pattern;

/**
 * LLM이 쓴 값이나 인용이 다른 글에 실제로 있는지 확인한다.
 * 채점에서는 답안과, 문제 생성에서는 문제 자료와 대조할 때 쓴다.
 * */
public final class PracticeTextMatcher {

    private static final Pattern DIGIT_GROUPING_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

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
        if (value == null || value.isBlank() || text == null) {
            return false;
        }

        String target = removeDigitGrouping(normalize(value));
        String source = removeDigitGrouping(normalize(text));

        int start = source.indexOf(target);
        while (start >= 0) {
            if (!isPartOfLongerNumber(source, start, start + target.length())) {
                return true;
            }
            start = source.indexOf(target, start + 1);
        }

        return false;
    }

    // 찾은 자리의 숫자가 앞이나 뒤로 더 이어지는지 본다. 자릿수 구분 쉼표와 소수점도 이어진 것으로 본다.
    private static boolean isPartOfLongerNumber(String text, int start, int end) {
        boolean continuesBefore = Character.isDigit(text.charAt(start))
                && (isDigitAt(text, start - 1)
                || (isNumberSeparatorAt(text, start - 1) && isDigitAt(text, start - 2)));

        boolean continuesAfter = Character.isDigit(text.charAt(end - 1))
                && (isDigitAt(text, end)
                || (isNumberSeparatorAt(text, end) && isDigitAt(text, end + 1)));

        return continuesBefore || continuesAfter;
    }

    private static boolean isDigitAt(String text, int index) {
        return index >= 0 && index < text.length() && Character.isDigit(text.charAt(index));
    }

    private static boolean isNumberSeparatorAt(String text, int index) {
        return index >= 0 && index < text.length() && (text.charAt(index) == ',' || text.charAt(index) == '.');
    }

    private static String removeDigitGrouping(String text) {
        return DIGIT_GROUPING_COMMA.matcher(text).replaceAll("");
    }

    // LLM이 옮겨 적으면서 줄바꿈과 띄어쓰기 개수를 바꾸는 경우가 있어 공백은 하나로 맞춰 비교한다.
    private static String normalize(String text) {
        return WHITESPACE.matcher(text.strip()).replaceAll(" ");
    }
}
