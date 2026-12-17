package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM이 쓴 판정 근거와 총평에서 찾기 항목의 정답 값을 가린다.
 * 정답 값은 채점을 위해 LLM에 보내지만 참여자에게는 비공개라서, 지시문만으로는 새는 것을 막을 수 없다.
 * 참여자가 답안에 직접 적은 값은 이미 아는 값이라 가리지 않는다.
 * */
@Component
public class PracticeHiddenValueMasker {

    public static final String MASK = "[비공개 값]";
    private static final Pattern DIGIT_GROUP_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");

    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\d+(?:[.,]\\d+)*");

    /**
     * 판정의 근거와 조건별 인용에서, 답안에 없는 정답 값을 가린다.
     *
     * @param practiceJudgments LLM의 판정
     * @param practiceCriteriaList 문제의 평가 항목
     * @param content 참여자의 답안
     * @return 정답 값을 가린 판정. 가릴 값이 없으면 받은 그대로
     * */
    public List<PracticeJudgment> maskJudgments(List<PracticeJudgment> practiceJudgments,
                                                List<PracticeCriteria> practiceCriteriaList, String content) {
        List<Pattern> hiddenValuePatterns = hiddenValuePatterns(practiceCriteriaList, content);
        if (hiddenValuePatterns.isEmpty()) {
            return practiceJudgments;
        }

        return practiceJudgments.stream()
                .map(practiceJudgment -> new PracticeJudgment(
                        practiceJudgment.practiceCriteriaId(),
                        practiceJudgment.met(),
                        maskChecks(practiceJudgment.checks(), hiddenValuePatterns),
                        mask(practiceJudgment.reason(), hiddenValuePatterns)))
                .toList();
    }

    /**
     * 총평에서, 답안에 없는 정답 값을 가린다.
     *
     * @param summary LLM이 쓴 총평
     * @param practiceCriteriaList 문제의 평가 항목
     * @param content 참여자의 답안
     * @return 정답 값을 가린 총평
     * */
    public String maskSummary(String summary, List<PracticeCriteria> practiceCriteriaList, String content) {
        return mask(summary, hiddenValuePatterns(practiceCriteriaList, content));
    }

    private List<ConditionCheck> maskChecks(List<ConditionCheck> checks, List<Pattern> hiddenValuePatterns) {
        if (checks == null) {
            return null;
        }

        return checks.stream()
                .map(check -> new ConditionCheck(check.no(), check.met(),
                        check.evidence() == null ? null : check.evidence().stream()
                                .map(quote -> mask(quote, hiddenValuePatterns))
                                .toList()))
                .toList();
    }

    // 찾기 항목의 정답 값 중 답안에 적히지 않은 것만 가릴 대상으로 고른다.
    private List<Pattern> hiddenValuePatterns(List<PracticeCriteria> practiceCriteriaList, String content) {
        String answer = content == null ? "" : content;

        return practiceCriteriaList.stream()
                .filter(practiceCriteria -> practiceCriteria.getItemType() == CriteriaType.FIND)
                .map(PracticeCriteria::getExpectedValue)
                .filter(Objects::nonNull)
                .filter(expectedValue -> !expectedValue.isBlank())
                .flatMap(expectedValue -> valueVariants(expectedValue).stream())
                .distinct()
                .map(PracticeHiddenValueMasker::valuePattern)
                .filter(pattern -> !pattern.matcher(answer).find())
                .toList();
    }

    // 단위가 붙은 값(3020ms)은 LLM이 단위를 떼고 숫자만 쓰기도 해서 숫자만도 가린다.
    private static List<String> valueVariants(String expectedValue) {
        String value = expectedValue.strip();
        Matcher number = LEADING_NUMBER.matcher(value);

        if (number.find() && number.end() < value.length()) {
            return List.of(value, number.group());
        }

        return List.of(value);
    }

    private String mask(String text, List<Pattern> hiddenValuePatterns) {
        if (text == null) {
            return null;
        }

        String masked = text;
        for (Pattern pattern : hiddenValuePatterns) {
            masked = pattern.matcher(masked).replaceAll(Matcher.quoteReplacement(MASK));
        }

        return masked;
    }

    /**
     * 정답 값을 찾는 패턴을 만든다.
     * LLM은 값을 옮기면서 자릿수 쉼표를 넣거나(3020 → 3,020) 숫자와 단위를 띄우거나 대소문자를 바꾸므로 그 차이는 같은 값으로 본다.
     * 더 긴 숫자의 일부(3020을 찾는데 13020)는 같은 값으로 보지 않는다.
     * */
    static Pattern valuePattern(String expectedValue) {
        // 정답에 자릿수 쉼표가 있으면(1,180) 지우고 패턴을 만든다. 숫자 사이마다 쉼표를 선택으로 두므로 1,180과 1180을 모두 찾는다.
        String value = DIGIT_GROUP_COMMA.matcher(expectedValue.strip()).replaceAll("");
        StringBuilder regex = new StringBuilder();

        if (Character.isDigit(value.charAt(0))) {
            regex.append("(?<![\\d])(?<![\\d][.,])");
        }

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            if (Character.isWhitespace(c)) {
                if (!Character.isWhitespace(value.charAt(i - 1))) {
                    regex.append("\\s+");
                }
                continue;
            }

            regex.append(Pattern.quote(String.valueOf(c)));

            // 숫자와 단위 사이의 띄어쓰기(3020 ms)는 있어도 없어도 같은 값으로 본다.
            boolean nextIsUnit = i + 1 < value.length()
                    && !Character.isDigit(value.charAt(i + 1)) && !Character.isWhitespace(value.charAt(i + 1))
                    && value.charAt(i + 1) != ',' && value.charAt(i + 1) != '.';
            if (Character.isDigit(c) && nextIsUnit) {
                regex.append("\\s*");
            }

            boolean nextIsDigit = i + 1 < value.length() && Character.isDigit(value.charAt(i + 1));
            if (Character.isDigit(c) && nextIsDigit) {
                regex.append(",?");
            }
        }

        if (Character.isDigit(value.charAt(value.length() - 1))) {
            regex.append("(?![\\d])(?![.,][\\d])");
        }

        return Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
