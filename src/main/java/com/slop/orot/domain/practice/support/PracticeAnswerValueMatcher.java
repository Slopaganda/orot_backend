package com.slop.orot.domain.practice.support;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PracticeAnswerValueMatcher {

    private static final Pattern DIGIT_GROUPING_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    // 정답 값의 종류
    private static final Pattern TIME_VALUE = Pattern.compile("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final Pattern DATE_VALUE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern NUMBER_VALUE = Pattern.compile("\\d+(?:\\.\\d+)?");

    // "4만", "1억 8,450만", "3.5만"의 한 토막. 백업, 조건처럼 단위로 시작하는 낱말은 뺀다
    private static final String NUMBER_START = "(?<!\\d)(?<!\\d[.,])";
    private static final Pattern KOREAN_NUMBER_TERM = Pattern.compile(
            NUMBER_START + "(\\d+(?:\\.\\d+)?)(십|백(?!업|엔|오|분)|천)?(만(?!큼|료|족|기)|억|조(?!건|회|정|각|합))?");
    // "40만 바꾸면"의 만은 '~만'일 수도 있어, 뒤에 세는 말이 올 때만 단위로 확정한다
    private static final Pattern COUNTER = Pattern.compile("\\s?(?:원|명|건|개|회|번|행|대|자|장|권|토큰)(?:(?![가-힣])|(?=[은는이가을를의에도로과와씩]))");

    // 끝자리 0만 다른 소수 (17.50과 17.5)
    private static final Pattern TRAILING_ZERO_DECIMAL = Pattern.compile(
            NUMBER_START + "\\d+\\.\\d*0(?!\\d)(?![.,]\\d)");
    private static final Pattern PERCENT = Pattern.compile("(?<=\\d)\\s*(?:%|퍼센트|프로(?!그|젝|세|토|필))");

    // "06:00", "오전 6시", "오후 7시 7분", "7:07 PM"
    private static final Pattern TIME = Pattern.compile(
            "(?:(오전|새벽|아침|낮|오후|저녁|밤|am|pm)\\s*)?(?<![\\d:])(\\d{1,2})"
                    + "(?::(\\d{2})(?::(\\d{2}))?|\\s*시(?!간)(?:\\s*(\\d{1,2})\\s*분(?:\\s*(\\d{1,2})\\s*초)?|\\s*(반)(?!드|복|영|응|대|면))?)"
                    + "(?!\\d)(?:\\s*(am|pm)(?![a-z]))?", Pattern.CASE_INSENSITIVE);

    // "2026-06-15", "2026.6.15", "2026년 6월 15일"
    private static final Pattern DATE = Pattern.compile(
            "(?<!\\d)(\\d{4})\\s*[-./년]\\s*(\\d{1,2})\\s*[-./월]\\s*(\\d{1,2})(?!\\d)");
    private static final Pattern DATE_WITHOUT_YEAR = Pattern.compile(
            "(?<!\\d)(?<!년\\s{0,3})(\\d{1,2})월\\s*(\\d{1,2})일");

    private PracticeAnswerValueMatcher() {
    }

    /**
     * 답안에 정답 값이 있는지 본다. 40,000과 4만, 06:00과 오전 6시처럼 표기만 다르면 같은 값으로 본다.
     * 48시간과 2일처럼 단위를 바꿔 계산해야 하는 값은 같은 값으로 보지 않는다.
     *
     * @param expectedValue 정답 값
     * @param answer        참여자의 답안
     * @return 같은 값이 있으면 true, 정답 값이나 답안이 비었으면 false
     */
    public static boolean contains(String expectedValue, String answer) {
        if (expectedValue == null || expectedValue.isBlank() || answer == null) {
            return false;
        }

        String value = removeDigitGrouping(expectedValue.strip());
        // 공백이 여러 칸이거나 줄이 바뀌어도 한 칸처럼 읽는다
        answer = WHITESPACE.matcher(answer).replaceAll(" ");

        // 시각과 날짜는 글자가 아니라 뜻으로만 비교한다. "오후 06:00"은 06:00이 아니다
        Matcher time = TIME_VALUE.matcher(value);
        if (time.matches()) {
            return containsTime(time, answer);
        }

        Matcher date = DATE_VALUE.matcher(value);
        if (date.matches()) {
            return containsDate(date, answer);
        }

        String source = PERCENT.matcher(removeDigitGrouping(answer)).replaceAll("%");
        if (NUMBER_VALUE.matcher(value).matches()) {
            return containsNumber(value, source);
        }

        return PracticeTextMatcher.containsValue(value, source);
    }

    /**
     * 답안의 숫자 중에 정답과 같은 수가 있는지 본다.
     */
    private static boolean containsNumber(String value, String source) {
        BigDecimal expected = new BigDecimal(value);

        // 1. 만, 억 같은 단위로 쓴 수를 읽어 비교
        StringBuilder rest = new StringBuilder(source);
        Matcher term = KOREAN_NUMBER_TERM.matcher(source);
        int from = 0;

        while (term.find(from)) {
            from = term.end();
            if (term.group(2) == null && term.group(3) == null) {
                continue;
            }

            int start = term.start();
            KoreanNumber number = readKoreanNumber(term, source);
            if (number.value().compareTo(expected) == 0) {
                return true;
            }

            // "4만"의 4를 정답 4로 보지 않게, 단위가 확실한 수는 지운다
            if (number.certain()) {
                blank(rest, start, number.end());
            }
            from = number.end();
        }

        // 2. 숫자로 쓴 수 비교
        if (PracticeTextMatcher.containsValue(expected.stripTrailingZeros().toPlainString(), rest.toString())) {
            return true;
        }

        return TRAILING_ZERO_DECIMAL.matcher(rest).results()
                .anyMatch(decimal -> new BigDecimal(decimal.group()).compareTo(expected) == 0);
    }

    /**
     * 찾은 토막부터 "1억 8450만"처럼 이어지는 토막을 더해 한 수로 읽는다.
     * 단위가 작아지는 동안만 이어진 것으로 본다. "3만 5만"은 서로 다른 두 수다.
     */
    private static KoreanNumber readKoreanNumber(Matcher term, String source) {
        BigDecimal total = BigDecimal.ZERO;
        // 만, 억이 나오기 전까지 모은 수. "1천2백만"의 1,200
        BigDecimal section = BigDecimal.ZERO;
        BigDecimal lastLargeUnit = null;
        BigDecimal lastSmallUnit = null;
        int terms = 0;
        int end = term.start();

        do {
            BigDecimal smallUnit = unitOf(term.group(2));
            BigDecimal largeUnit = unitOf(term.group(3));
            BigDecimal number = new BigDecimal(term.group(1)).multiply(smallUnit);

            boolean smaller = lastSmallUnit == null || number.compareTo(lastSmallUnit) < 0;
            boolean fits = lastLargeUnit == null
                    || (largeUnit.compareTo(lastLargeUnit) < 0 && number.multiply(largeUnit).compareTo(lastLargeUnit) < 0);
            // "4만 5개"처럼 띄어 쓴 짧은 숫자는 이어진 수가 아니다. "4만 5000"과 "2백 30원"만 잇는다
            boolean separate = terms > 0 && term.group(2) == null && term.group(3) == null
                    && source.charAt(term.start() - 1) == ' ' && term.group(1).length() < 3
                    && !source.startsWith("원", term.end()) && !source.startsWith(" 원", term.end());
            if (!smaller || !fits || separate) {
                break;
            }

            section = section.add(number);
            lastSmallUnit = smallUnit;
            if (term.group(3) != null) {
                total = total.add(section.multiply(largeUnit));
                section = BigDecimal.ZERO;
                lastLargeUnit = largeUnit;
                lastSmallUnit = null;
            }

            terms++;
            end = term.end();
            // 단위 없이 끝난 숫자 뒤로는 이어지지 않는다
            if (term.group(2) == null && term.group(3) == null) {
                break;
            }
        } while (term.find(nextStart(source, end)) && term.start() == nextStart(source, end));

        boolean onlyMan = terms == 1 && source.charAt(end - 1) == '만' && Character.isDigit(source.charAt(end - 2));
        boolean certain = !onlyMan || COUNTER.matcher(source).region(end, source.length()).lookingAt();

        return new KoreanNumber(total.add(section), end, certain);
    }

    private static int nextStart(String source, int end) {
        return end < source.length() && source.charAt(end) == ' ' ? end + 1 : end;
    }

    private static BigDecimal unitOf(String unit) {
        return switch (unit) {
            case "십" -> BigDecimal.valueOf(10);
            case "백" -> BigDecimal.valueOf(100);
            case "천" -> BigDecimal.valueOf(1_000);
            case "만" -> BigDecimal.valueOf(10_000);
            case "억" -> BigDecimal.valueOf(100_000_000);
            case "조" -> BigDecimal.valueOf(1_000_000_000_000L);
            case null, default -> BigDecimal.ONE;
        };
    }

    private static void blank(StringBuilder text, int start, int end) {
        for (int i = start; i < end; i++) {
            text.setCharAt(i, ' ');
        }
    }

    /**
     * 답안의 시각 중에 정답과 같은 시각이 있는지 본다. 오전·오후가 없으면 24시간제로 읽는다.
     * 정답에 초가 있으면 초까지 같아야 하고, 없으면 분까지만 본다.
     */
    private static boolean containsTime(Matcher expected, String answer) {
        int hour = Integer.parseInt(expected.group(1));
        int minute = Integer.parseInt(expected.group(2));
        String second = expected.group(3);

        return TIME.matcher(answer).results().anyMatch(time -> {
            String marker = time.group(1) != null ? time.group(1) : time.group(8);
            String minuteText = time.group(3) != null ? time.group(3) : time.group(5);
            String secondText = time.group(4) != null ? time.group(4) : time.group(6);
            int answerMinute = time.group(7) != null ? 30 : minuteText == null ? 0 : Integer.parseInt(minuteText);

            return toHour24(marker, Integer.parseInt(time.group(2))) == hour
                    && answerMinute == minute
                    && (second == null
                    || (secondText != null && Integer.parseInt(secondText) == Integer.parseInt(second)));
        });
    }

    private static int toHour24(String marker, int hour) {
        if (marker == null || hour > 12) {
            return hour;
        }

        return switch (marker.toLowerCase()) {
            case "오전", "새벽", "아침", "am" -> hour % 12;
            // 낮 11시는 11시, 낮 2시는 14시다
            case "낮" -> hour < 6 ? hour + 12 : hour;
            // 밤 12시는 0시, 밤 1시는 1시, 밤 9시는 21시다
            case "밤" -> hour == 12 ? 0 : hour < 6 ? hour : hour + 12;
            default -> hour % 12 + 12;
        };
    }

    /**
     * 답안의 날짜 중에 정답과 같은 날짜가 있는지 본다. "6월 15일"처럼 연도를 뺀 날짜는 월과 일만 본다.
     */
    private static boolean containsDate(Matcher expected, String answer) {
        int year = Integer.parseInt(expected.group(1));
        int month = Integer.parseInt(expected.group(2));
        int day = Integer.parseInt(expected.group(3));

        return DATE.matcher(answer).results()
                .anyMatch(date -> Integer.parseInt(date.group(1)) == year
                        && Integer.parseInt(date.group(2)) == month
                        && Integer.parseInt(date.group(3)) == day)
                || DATE_WITHOUT_YEAR.matcher(answer).results()
                .anyMatch(date -> Integer.parseInt(date.group(1)) == month
                        && Integer.parseInt(date.group(2)) == day);
    }

    private static String removeDigitGrouping(String text) {
        return DIGIT_GROUPING_COMMA.matcher(text).replaceAll("");
    }

    private record KoreanNumber(BigDecimal value, int end, boolean certain) {
    }
}
