package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * LLM이 쓴 판정 근거와 총평에서 찾기 항목의 정답 값이 든 문장을 뺀다.
 * 정답 값은 채점을 위해 LLM에 보내지만 참여자에게는 비공개라서, 지시문만으로는 새는 것을 막을 수 없다.
 * 참여자가 답안에 직접 적은 값은 이미 아는 값이라 그대로 둔다.
 * */
@Component
public class PracticeHiddenValueMasker {

    // 문장을 빼고 나서 남은 글이 없을 때 대신 보여 주는 글
    static final String EMPTY_REASON = "평가 기준과 답안을 비교해 놓친 부분이 있는지 확인해 주세요.";
    static final String EMPTY_FIND_REASON = PracticeScoreCalculator.VALUE_NOT_FOUND_REASON;
    static final String EMPTY_SUMMARY = "항목별 채점 이유를 확인해 주세요.";

    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");
    private static final Pattern LEADING_CONNECTIVE = Pattern.compile(
            "^(?:따라서|그래서|그러므로|하지만|그러나|다만|또한|또|그리고|오히려|더구나|특히),?\\s+");
    private static final Pattern DIGIT_GROUP_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");

    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\d+(?:[.,]\\d+)*");

    /**
     * 판정의 근거에서, 답안에 없는 정답 값이 든 문장을 뺀다.
     *
     * @param practiceJudgments LLM의 판정
     * @param practiceCriteriaList 문제의 평가 항목
     * @param content 참여자의 답안
     * @return 정답 값이 든 문장을 뺀 판정. 뺄 문장이 없으면 받은 그대로
     * */
    public List<PracticeJudgment> maskJudgments(List<PracticeJudgment> practiceJudgments,
                                                List<PracticeCriteria> practiceCriteriaList, String content) {
        List<String> hiddenValues = hiddenValues(practiceCriteriaList, content);
        if (hiddenValues.isEmpty()) {
            return practiceJudgments;
        }

        Set<Long> findIds = practiceCriteriaList.stream()
                .filter(practiceCriteria -> practiceCriteria.getItemType() == CriteriaType.FIND)
                .map(PracticeCriteria::getPracticeCriteriaId)
                .collect(Collectors.toSet());

        return practiceJudgments.stream()
                .map(practiceJudgment -> new PracticeJudgment(
                        practiceJudgment.practiceCriteriaId(),
                        practiceJudgment.met(),
                        practiceJudgment.checks(),
                        mask(practiceJudgment.reason(), hiddenValues,
                                findIds.contains(practiceJudgment.practiceCriteriaId()) ? EMPTY_FIND_REASON : EMPTY_REASON)))
                .toList();
    }

    /**
     * 총평에서, 답안에 없는 정답 값이 든 문장을 뺀다.
     *
     * @param summary LLM이 쓴 총평
     * @param practiceCriteriaList 문제의 평가 항목
     * @param content 참여자의 답안
     * @return 정답 값이 든 문장을 뺀 총평
     * */
    public String maskSummary(String summary, List<PracticeCriteria> practiceCriteriaList, String content) {
        return mask(summary, hiddenValues(practiceCriteriaList, content), EMPTY_SUMMARY);
    }

    // 찾기 항목의 정답 값 중 답안에 적히지 않은 것만 숨길 대상으로 고른다.
    private List<String> hiddenValues(List<PracticeCriteria> practiceCriteriaList, String content) {
        String answer = content == null ? "" : content;

        return practiceCriteriaList.stream()
                .filter(practiceCriteria -> practiceCriteria.getItemType() == CriteriaType.FIND)
                .map(PracticeCriteria::getExpectedValue)
                .filter(Objects::nonNull)
                .filter(expectedValue -> !expectedValue.isBlank())
                .flatMap(expectedValue -> valueVariants(expectedValue).stream())
                .distinct()
                .filter(value -> !isWritten(value, answer))
                .toList();
    }

    // "4만 원"처럼 표기만 다르게 쓴 값도 적은 것으로 본다.
    private static boolean isWritten(String value, String text) {
        return valuePattern(value).matcher(text).find() || PracticeAnswerValueMatcher.contains(value, text);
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

    // 값만 다른 글자로 바꾸면 문장이 어색해져서, 값이 든 문장을 통째로 뺀다.
    private String mask(String text, List<String> hiddenValues, String emptyText) {
        if (text == null || hiddenValues.stream().noneMatch(value -> isWritten(value, text))) {
            return text;
        }

        List<String> sentences = new ArrayList<>();
        boolean removed = false;

        for (String sentence : SENTENCE_END.split(text)) {
            if (hiddenValues.stream().anyMatch(value -> isWritten(value, sentence))) {
                removed = true;
                continue;
            }

            // 앞 문장을 뺐으면 "따라서"처럼 앞 문장을 받는 말도 뺀다
            sentences.add(removed ? LEADING_CONNECTIVE.matcher(sentence).replaceFirst("") : sentence);
            removed = false;
        }

        return sentences.isEmpty() ? emptyText : String.join(" ", sentences);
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
