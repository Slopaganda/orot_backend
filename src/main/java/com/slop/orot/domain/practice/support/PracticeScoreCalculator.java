package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeJudgment;
import com.slop.orot.domain.practice.entity.ConditionCheck;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.Verdict;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class PracticeScoreCalculator {

    private static final Pattern DIGIT_GROUPING_COMMA = Pattern.compile("(?<=\\d),(?=\\d{3}(?!\\d))");

    /**
     * 평가 항목 하나의 채점 결과 계산
     * 점수는 LLM이 아니라 여기서 계산하며, LLM의 판정은 답안과 대조해 확인된 것만 인정한다.
     *
     * @param practiceSubmission 채점할 풀이
     * @param practiceCriteria 채점할 평가 항목
     * @param practiceJudgment 이 항목에 대한 LLM의 판정
     * @return 판정, 점수, 조건별 결과가 담긴 채점 결과 (저장 전)
     * @throws IllegalArgumentException LLM의 판정이 평가 항목과 맞지 않을 때
     * */
    public PracticeScore calculate(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                                   PracticeJudgment practiceJudgment) {
        return calculate(practiceSubmission, practiceCriteria, practiceJudgment, practiceJudgment);
    }

    /**
     * 평가 항목 하나의 채점 결과 계산. 점수는 LLM이 낸 판정 그대로 계산하고, 저장할 근거와 인용은 따로 받은 것을 쓴다.
     * 정답 값을 가린 인용으로 계산하면 답안에 있던 인용이 답안과 달라져 충족이 불충족이 되므로 둘을 나눈다.
     *
     * @param practiceSubmission 채점할 풀이
     * @param practiceCriteria 채점할 평가 항목
     * @param practiceJudgment 이 항목에 대한 LLM의 판정 (점수 계산용)
     * @param displayedJudgment 같은 판정에서 정답 값을 가린 것 (저장용)
     * @return 판정, 점수, 조건별 결과가 담긴 채점 결과 (저장 전)
     * @throws IllegalArgumentException LLM의 판정이 평가 항목과 맞지 않을 때
     * */
    public PracticeScore calculate(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                                   PracticeJudgment practiceJudgment, PracticeJudgment displayedJudgment) {
        if (practiceJudgment.reason() == null || practiceJudgment.reason().isBlank()) {
            throw new IllegalArgumentException("판정 근거가 없습니다.");
        }

        if (practiceCriteria.getItemType() == CriteriaType.FIND) {
            return calculateFind(practiceSubmission, practiceCriteria, practiceJudgment, displayedJudgment);
        }

        return calculateJudge(practiceSubmission, practiceCriteria, practiceJudgment, displayedJudgment);
    }

    private PracticeScore calculateFind(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                                        PracticeJudgment practiceJudgment, PracticeJudgment displayedJudgment) {
        // 찾기 항목에 조건별 결과가 오면 판단 항목 모양으로 답한 것이다. met을 믿을 수 없으므로 거절해 다시 받는다.
        if (practiceJudgment.checks() != null) {
            throw new IllegalArgumentException("찾기 항목의 판정에 조건별 결과가 있습니다.");
        }

        // 답안에 정답 값이 없으면 LLM이 찾았다고 해도 인정하지 않는다.
        boolean found = practiceJudgment.met()
                && containsValue(practiceCriteria.getExpectedValue(), practiceSubmission.getContent());

        return PracticeScore.builder()
                .practiceSubmission(practiceSubmission)
                .practiceCriteria(practiceCriteria)
                .verdict(found ? Verdict.MET : Verdict.NONE)
                .score(found ? practiceCriteria.getMaxScore() : 0)
                .reason(displayedJudgment.reason())
                .build();
    }

    private PracticeScore calculateJudge(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                                         PracticeJudgment practiceJudgment, PracticeJudgment displayedJudgment) {
        int conditionCount = practiceCriteria.getConditions().size();
        List<ConditionCheck> checks = withEvidenceOf(
                verifyChecks(conditionCount, practiceJudgment.checks(), practiceSubmission.getContent()),
                displayedJudgment.checks());

        int metCount = (int) checks.stream()
                .filter(ConditionCheck::met)
                .count();

        // 배점 × 충족 수 ÷ 조건 수를 반올림한다. 소수 계산의 오차를 피하려고 정수로만 계산한다.
        int score = (practiceCriteria.getMaxScore() * metCount * 2 + conditionCount) / (conditionCount * 2);

        Verdict verdict = Verdict.PARTIAL;
        if (metCount == conditionCount) {
            verdict = Verdict.MET;
        } else if (metCount == 0) {
            verdict = Verdict.NONE;
        }

        return PracticeScore.builder()
                .practiceSubmission(practiceSubmission)
                .practiceCriteria(practiceCriteria)
                .verdict(verdict)
                .score(score)
                .checks(checks)
                .reason(displayedJudgment.reason())
                .build();
    }

    private List<ConditionCheck> verifyChecks(int conditionCount, List<ConditionCheck> checks, String content) {
        if (checks == null || checks.size() != conditionCount) {
            throw new IllegalArgumentException("조건별 결과의 개수가 채점 조건과 다릅니다.");
        }

        List<ConditionCheck> sortedChecks = checks.stream()
                .sorted(Comparator.comparingInt(ConditionCheck::no))
                .toList();

        for (int i = 0; i < conditionCount; i++) {
            if (sortedChecks.get(i).no() != i + 1) {
                throw new IllegalArgumentException("조건별 결과의 번호가 채점 조건과 다릅니다.");
            }
        }

        // 충족이라고 한 조건도 인용이 답안에 그대로 있을 때만 인정한다.
        return sortedChecks.stream()
                .map(check -> new ConditionCheck(
                        check.no(),
                        check.met() && isAllQuoted(check.evidence(), content),
                        check.evidence() == null ? List.of() : check.evidence()))
                .toList();
    }

    // 확인한 충족 여부는 그대로 두고, 저장할 인용만 같은 번호의 가린 인용으로 바꾼다.
    private List<ConditionCheck> withEvidenceOf(List<ConditionCheck> verifiedChecks, List<ConditionCheck> displayedChecks) {
        if (displayedChecks == null) {
            return verifiedChecks;
        }

        Map<Integer, List<String>> evidenceByNo = displayedChecks.stream()
                .collect(Collectors.toMap(ConditionCheck::no,
                        check -> check.evidence() == null ? List.of() : check.evidence(), (a, b) -> a));

        return verifiedChecks.stream()
                .map(check -> new ConditionCheck(check.no(), check.met(),
                        evidenceByNo.getOrDefault(check.no(), check.evidence())))
                .toList();
    }

    private boolean isAllQuoted(List<String> evidence, String content) {
        if (evidence == null || evidence.isEmpty()) {
            return false;
        }

        return evidence.stream()
                .allMatch(quote -> isQuoted(quote, content));
    }

    private boolean isQuoted(String quote, String content) {
        if (quote == null || quote.isBlank()) {
            return false;
        }

        return normalize(content).contains(normalize(quote));
    }

    // 정답 값이 더 긴 숫자의 일부로만 들어 있으면(3200ms를 찾는데 13200ms, 200을 찾는데 3,200) 정답으로 보지 않는다.
    private boolean containsValue(String expectedValue, String content) {
        if (expectedValue == null || expectedValue.isBlank()) {
            return false;
        }

        String value = removeDigitGrouping(normalize(expectedValue));
        String text = removeDigitGrouping(normalize(content));

        int start = text.indexOf(value);
        while (start >= 0) {
            if (!isPartOfLongerNumber(text, start, start + value.length())) {
                return true;
            }
            start = text.indexOf(value, start + 1);
        }

        return false;
    }

    // 찾은 자리의 숫자가 앞이나 뒤로 더 이어지는지 본다. 자릿수 구분 쉼표와 소수점도 이어진 것으로 본다.
    private boolean isPartOfLongerNumber(String text, int start, int end) {
        boolean continuesBefore = Character.isDigit(text.charAt(start))
                && (isDigitAt(text, start - 1)
                || (isNumberSeparatorAt(text, start - 1) && isDigitAt(text, start - 2)));

        boolean continuesAfter = Character.isDigit(text.charAt(end - 1))
                && (isDigitAt(text, end)
                || (isNumberSeparatorAt(text, end) && isDigitAt(text, end + 1)));

        return continuesBefore || continuesAfter;
    }

    private boolean isDigitAt(String text, int index) {
        return index >= 0 && index < text.length() && Character.isDigit(text.charAt(index));
    }

    private boolean isNumberSeparatorAt(String text, int index) {
        return index >= 0 && index < text.length() && (text.charAt(index) == ',' || text.charAt(index) == '.');
    }

    // 자릿수 쉼표는 있어도 없어도 같은 값으로 본다(1,180과 1180).
    private String removeDigitGrouping(String text) {
        return DIGIT_GROUPING_COMMA.matcher(text).replaceAll("");
    }

    // LLM이 인용을 옮기면서 줄바꿈과 띄어쓰기 개수를 바꾸는 경우가 있어 공백은 하나로 맞춰 비교한다.
    private String normalize(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }
}
