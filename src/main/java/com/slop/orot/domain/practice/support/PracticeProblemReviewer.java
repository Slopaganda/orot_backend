package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 형식 검증을 통과한 문제 초안의 숫자와 출제 의도가 자료와 맞는지 저장 전에 확인한다. (PRAC-002)
 * 판정은 모두 코드가 한다. 노션 검수 시험에서 LLM에게 계산이나 같은 값인지를 맡기면 틀린 숫자를 놓쳤다.
 * 걸린 문제는 버리지 않고 확인 필요(NEEDS_CHECK)로 저장해 관리자가 고친다.
 * */
@Component
public class PracticeProblemReviewer {

    // 자료에 적혀 있지 않아도 계산식에 쓸 수 있는 단위 환산 숫자 (백분율, 시간, 날짜, 용량)
    private static final Set<BigDecimal> UNIT_CONSTANTS = Set.of(
            new BigDecimal("1"), new BigDecimal("2"), new BigDecimal("7"), new BigDecimal("12"),
            new BigDecimal("24"), new BigDecimal("30"), new BigDecimal("60"), new BigDecimal("100"),
            new BigDecimal("365"), new BigDecimal("1000"), new BigDecimal("1024"));

    /**
     * 문제 초안을 검수한다.
     * - 계산식을 직접 계산해, 적힌 관계(=, !=, >, <)가 맞는지 본다.
     * - 계산식의 숫자가 자료에 실제로 적혀 있거나, 자료의 숫자로 맞게 계산해 나온 결과인지 본다.
     * - 출제 의도의 단서가 자료에 실제로 있는지 본다.
     *
     * @param draft 형식 검증을 통과한 문제 초안
     * @return 확인이 필요한 이유 목록. 비어 있으면 공개해도 된다
     * */
    public List<String> review(PracticeProblemDraft draft) {
        List<String> reasons = new ArrayList<>();

        List<PracticeFormula> formulas = draft.formulas().stream().map(PracticeFormula::parse).toList();
        Set<BigDecimal> derived = derivedNumbers(formulas, draft.situation());
        for (PracticeFormula formula : formulas) {
            reviewFormula(formula, draft.situation(), derived, reasons);
        }

        for (PracticeClueDraft clue : draft.clues()) {
            if (!PracticeTextMatcher.containsQuote(clue.quote(), draft.situation())) {
                reasons.add("출제 의도의 단서가 문제 자료에 없습니다: \"" + clue.quote().strip() + "\"");
            }
        }

        return reasons;
    }

    /**
     * 자료의 숫자로 계산해 나온 결과 숫자를 모은다. 지원자가 직접 계산해야 하는 합계나 차이는 자료에 적혀 있지 않은 게 정상이다.
     * "=" 계산식이 실제로 맞고, 그 식에서 자료에 없는 숫자가 하나뿐이며, 그 숫자가 한쪽에 홀로 적혀 있고
     * 반대쪽 숫자가 모두 자료나 이미 확인한 계산 결과에 있으면 계산 결과로 본다.
     * 이렇게 얻은 숫자는 다른 계산식에서 자료의 숫자처럼 쓸 수 있다. 모든 숫자가 코드가 확인한 계산을 거쳐 자료로 이어진다.
     * */
    private Set<BigDecimal> derivedNumbers(List<PracticeFormula> formulas, String situation) {
        Set<BigDecimal> derived = new LinkedHashSet<>();
        boolean added = true;
        while (added) {
            added = false;
            for (PracticeFormula formula : formulas) {
                if (!"=".equals(formula.relation()) || !formula.holds()) {
                    continue;
                }
                List<String> missing = missingNumbers(formula, situation, derived);
                // 자료에 없는 숫자가 한쪽 전체의 값(계산 결과)일 때만 인정한다. "90,000 * 2 = 180,000"의 90,000처럼
                // 계산에 넣은 숫자가 자료에 없으면 지어낸 숫자다.
                if (missing.size() == 1 && isResultOf(formula, valueOf(missing.get(0)), situation, derived)) {
                    added |= derived.add(valueOf(missing.get(0)));
                }
            }
        }
        return derived;
    }

    // 결과 숫자가 한쪽에 홀로 적혀 있고, 반대쪽 숫자가 모두 근거가 있을 때만 계산 결과로 본다.
    // "90000 = 90000"은 반대쪽의 90000도 근거가 없으므로 자기 자신을 근거로 삼지 못한다.
    private boolean isResultOf(PracticeFormula formula, BigDecimal value, String situation, Set<BigDecimal> derived) {
        boolean leftIsResult = isSingle(formula.leftNumbers(), formula.left(), value)
                && formula.rightNumbers().stream().allMatch(number -> isGrounded(number, situation, derived));
        boolean rightIsResult = isSingle(formula.rightNumbers(), formula.right(), value)
                && formula.leftNumbers().stream().allMatch(number -> isGrounded(number, situation, derived));
        return leftIsResult || rightIsResult;
    }

    private boolean isSingle(List<String> sideNumbers, BigDecimal sideValue, BigDecimal value) {
        return sideNumbers.size() == 1 && sideValue.compareTo(value) == 0;
    }

    private List<String> missingNumbers(PracticeFormula formula, String situation, Set<BigDecimal> derived) {
        return formula.numbers().stream()
                .filter(number -> !isGrounded(number, situation, derived))
                .distinct()
                .toList();
    }

    // 단위 숫자이거나, 자료에 부호까지 같게 적혀 있거나, 이미 확인한 계산 결과면 근거가 있다.
    // "-72000"은 자료에 "-72,000"이 있어야 한다. 자료의 72,000을 음수로 바꿔 쓴 것은 근거가 아니다.
    private boolean isGrounded(String number, String situation, Set<BigDecimal> derived) {
        return isUnitConstant(number)
                || PracticeTextMatcher.containsValue(number, situation)
                || derived.stream().anyMatch(value -> value.compareTo(valueOf(number)) == 0);
    }

    private void reviewFormula(PracticeFormula formula, String situation, Set<BigDecimal> derived, List<String> reasons) {
        if (!formula.holds()) {
            reasons.add("계산식이 맞지 않습니다: " + formula.line()
                    + " (왼쪽 " + plain(formula.left()) + ", 오른쪽 " + plain(formula.right()) + ")");
        }

        List<String> missingNumbers = missingNumbers(formula, situation, derived);

        if (!missingNumbers.isEmpty()) {
            reasons.add("계산식의 숫자 " + String.join(", ", missingNumbers) + "가 문제 자료에 없습니다: " + formula.line());
        }
    }

    private boolean isUnitConstant(String number) {
        BigDecimal value = valueOf(number);
        return UNIT_CONSTANTS.stream().anyMatch(constant -> constant.compareTo(value) == 0);
    }

    private static BigDecimal valueOf(String number) {
        return new BigDecimal(number.replace(",", ""));
    }

    private String plain(BigDecimal value) {
        return value.round(new MathContext(10)).stripTrailingZeros().toPlainString();
    }
}
