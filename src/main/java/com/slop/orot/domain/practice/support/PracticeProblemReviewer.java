package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.support.PracticeFormula.Literal;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 형식 검증을 통과한 문제 초안의 숫자와 출제 의도가 자료와 맞는지 저장 전에 확인한다. (PRAC-002)
 * 판정은 모두 코드가 한다. 노션 검수 시험에서 LLM에게 계산이나 같은 값인지를 맡기면 틀린 숫자를 놓쳤다.
 * 걸린 문제는 버리지 않고 확인 필요(NEEDS_CHECK)로 저장해 관리자가 고친다.
 * */
@Component
public class PracticeProblemReviewer {

    // 자료에 적혀 있지 않아도 곱셈·나눗셈에 쓸 수 있는 단위 환산 숫자 (백분율, 시간, 날짜, 용량)
    // "x * 60", "x / 100"처럼 환산에 쓸 때만 인정한다. "1000 > 365"처럼 숫자 자체를 비교하면 자료에 있어야 한다.
    private static final Set<BigDecimal> UNIT_CONSTANTS = Set.of(
            new BigDecimal("1"), new BigDecimal("2"), new BigDecimal("7"), new BigDecimal("12"),
            new BigDecimal("24"), new BigDecimal("30"), new BigDecimal("60"), new BigDecimal("100"),
            new BigDecimal("365"), new BigDecimal("1000"), new BigDecimal("1024"));
    // 숫자와 기호(. , : / - ~)가 빈칸 없이 붙어 있는 덩어리 하나. "10.0.2", "14:02:05", "2026-03-12"가 통째로 잡힌다.
    // "1e-3"처럼 지수로 쓴 숫자도 한 덩어리다. 나눠 읽으면 "1e-3%"의 3이 "3%"의 근거가 된다.
    private static final Pattern NUMBER_CHUNK = Pattern.compile("\\d+(?:[.,:/~∼\\-−–]\\d+|[eE][+\\-−]?\\d+)*");
    // 덩어리 전체가 이 모양일 때만 자료의 숫자로 본다. 자릿수 쉼표와 소수점 하나까지다.
    // 버전, 시각, 날짜, IP 주소, 지수로 쓴 숫자를 하나씩 가려내지 않는다. 평범한 숫자가 아닌 덩어리는 통째로 버려서
    // "배포 버전 10.0.2"의 10이나 "14:02:05"의 14가 계산식 숫자의 근거가 되지 않게 한다.
    private static final Pattern PLAIN_NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?");

    /**
     * 자료에 적힌 숫자 하나.
     *
     * @param magnitude 부호와 %를 뺀 크기
     * @param negative 앞에 부호로 마이너스가 붙었는지. "A-45"처럼 글자 바로 뒤의 -는 부호가 아니다.
     *                 "10-20"이나 "2024-03-11"은 숫자 덩어리라서 아예 자료 숫자로 읽지 않는다
     * @param percent 바로 뒤에 %가 붙었는지
     * */
    private record SituationNumber(BigDecimal magnitude, boolean negative, boolean percent) {
    }

    /**
     * 문제 초안을 검수한다.
     * - 계산식을 직접 계산해, 적힌 관계(=, !=, >, <)가 맞는지 본다.
     * - 계산식의 숫자가 자료에 실제로 적혀 있거나, 자료의 숫자로 맞게 계산해 나온 결과인지 본다.
     * - 출제 의도의 단서가 자료에 실제로 있는지 본다.
     *
     * @param draft 형식 검증을 통과한 문제 초안
     * @return 확인이 필요한 이유 목록. 비어 있어도 문제의 설명이 맞는지는 관리자가 확인해야 한다
     * */
    public List<String> review(PracticeProblemDraft draft) {
        List<String> reasons = new ArrayList<>();

        List<SituationNumber> situationNumbers = situationNumbers(draft.situation());
        List<PracticeFormula> formulas = draft.formulas().stream().map(PracticeFormula::parse).toList();
        Set<BigDecimal> derived = derivedNumbers(formulas, situationNumbers);
        for (PracticeFormula formula : formulas) {
            reviewFormula(formula, situationNumbers, derived, reasons);
        }

        // 단서 인용은 출제 의도에 "자료에 이렇게 적혀 있다"는 근거로 저장된다. 자료에 없는 글이면 근거가 거짓이다.
        // 형식 검증이 아니라 여기서 보므로, 마지막 시도에서 인용만 틀린 초안도 버리지 않고 확인 필요로 저장된다.
        // 서버가 붙인 머리글("■ 상황", "■ 자료 1.")은 LLM이 쓴 자료가 아니므로 빼고 찾는다.
        String content = PracticeGenerationResponseFormat.withoutSectionHeaders(draft.situation());
        for (PracticeClueDraft clue : draft.clues()) {
            if (!PracticeTextMatcher.containsQuote(clue.quote(), content)) {
                reasons.add("출제 의도의 단서가 문제 자료에 없습니다: \"" + clue.quote().strip() + "\"");
            }
        }

        return reasons;
    }

    /**
     * 자료의 숫자로 계산해 나온 결과 숫자를 모은다. 지원자가 직접 계산해야 하는 합계나 차이는 자료에 적혀 있지 않은 게 정상이다.
     * "=" 계산식이 실제로 맞고, 그 식에서 근거 없는 숫자가 하나뿐이며, 그 숫자가 한쪽에 홀로 적혀 있고
     * 반대쪽 숫자가 모두 근거가 있으면 계산 결과로 본다.
     * 이렇게 얻은 숫자는 다른 계산식에서 자료의 숫자처럼 쓸 수 있다. 모든 숫자가 코드가 확인한 계산을 거쳐 자료로 이어진다.
     * */
    private Set<BigDecimal> derivedNumbers(List<PracticeFormula> formulas, List<SituationNumber> situationNumbers) {
        Set<BigDecimal> derived = new LinkedHashSet<>();
        boolean added = true;
        while (added) {
            added = false;
            for (PracticeFormula formula : formulas) {
                if (!"=".equals(formula.relation()) || !formula.holds()) {
                    continue;
                }
                List<Literal> missing = missingNumbers(formula, situationNumbers, derived);
                // 근거 없는 숫자가 한쪽 전체의 값(계산 결과)일 때만 인정한다. "90,000 * 2 = 180,000"의 90,000처럼
                // 계산에 넣은 숫자에 근거가 없으면 지어낸 숫자다.
                if (missing.size() == 1 && isResultOf(formula, missing.get(0), situationNumbers, derived)) {
                    added |= derived.add(missing.get(0).value());
                }
            }
        }
        return derived;
    }

    // 결과 숫자가 한쪽에 홀로 적혀 있고, 반대쪽 숫자가 모두 근거가 있을 때만 계산 결과로 본다.
    // "90000 = 90000"은 반대쪽의 90000도 근거가 없으므로 자기 자신을 근거로 삼지 못한다.
    // 단위 환산 숫자라서 봐준 숫자만으로 계산한 결과("60 * 24 = 1,440")는 자료와 이어지지 않으므로 결과로 인정하지 않는다.
    // 자료에 "60분", "2회"가 적혀 있으면 "60 * 2 = 120"의 60과 2는 자료의 숫자이므로 120을 결과로 인정한다.
    private boolean isResultOf(PracticeFormula formula, Literal result, List<SituationNumber> situationNumbers,
                               Set<BigDecimal> derived) {
        boolean leftIsResult = isSingle(formula.leftNumbers(), formula.left(), result)
                && isGroundedSide(formula.rightNumbers(), situationNumbers, derived);
        boolean rightIsResult = isSingle(formula.rightNumbers(), formula.right(), result)
                && isGroundedSide(formula.leftNumbers(), situationNumbers, derived);
        return leftIsResult || rightIsResult;
    }

    private boolean isGroundedSide(List<Literal> side, List<SituationNumber> situationNumbers, Set<BigDecimal> derived) {
        return side.stream().allMatch(number -> isGrounded(number, situationNumbers, derived))
                && side.stream().anyMatch(number -> isSupported(number, situationNumbers, derived));
    }

    private boolean isSingle(List<Literal> sideNumbers, BigDecimal sideValue, Literal result) {
        return sideNumbers.size() == 1 && sideNumbers.get(0) == result && sideValue.compareTo(result.value()) == 0;
    }

    private List<Literal> missingNumbers(PracticeFormula formula, List<SituationNumber> situationNumbers,
                                         Set<BigDecimal> derived) {
        return formula.numbers().stream()
                .filter(number -> !isGrounded(number, situationNumbers, derived))
                .toList();
    }

    /**
     * 계산식에 써도 되는 숫자인지 본다. 자료로 뒷받침되는 숫자이거나, 곱셈·나눗셈에 쓴 단위 환산 숫자(x * 60, x / 100)면 된다.
     * */
    private boolean isGrounded(Literal number, List<SituationNumber> situationNumbers, Set<BigDecimal> derived) {
        return isSupported(number, situationNumbers, derived) || isUnitConversion(number);
    }

    /**
     * 계산식의 숫자가 자료로 뒷받침되는지 본다. 단위 환산 숫자라서 봐주는 것은 여기에 넣지 않는다.
     * - 자료에 크기, 부호, % 표기가 같게 적힌 숫자. 자료의 "37%"는 식의 "37%"만 뒷받침하고 "37"은 뒷받침하지 않는다.
     *   식은 37%를 0.37로, 37을 37로 계산하므로 표기가 다르면 다른 값이다. "-72,000"은 자료에도 마이너스가 있어야 한다
     * - 이미 확인한 계산 결과
     * 채점(FIND)의 값 대조와는 따로 둔다. 채점은 답안의 쓰는 방식을 너그럽게 봐야 하고, 검수는 자료를 엄격히 따라야 한다.
     * */
    private boolean isSupported(Literal number, List<SituationNumber> situationNumbers, Set<BigDecimal> derived) {
        boolean written = situationNumbers.stream().anyMatch(other ->
                other.magnitude().compareTo(number.magnitude()) == 0
                        && other.negative() == number.negative()
                        && other.percent() == number.percent());

        return written || derived.stream().anyMatch(value -> value.compareTo(number.value()) == 0);
    }

    private boolean isUnitConversion(Literal number) {
        return number.scaling() && !number.negative() && !number.percent()
                && UNIT_CONSTANTS.stream().anyMatch(constant -> constant.compareTo(number.magnitude()) == 0);
    }

    /**
     * 자료에 적힌 숫자를 부호와 %까지 읽는다. 서버가 붙인 "■ 자료 3."의 3은 자료 숫자가 아니므로 빼고 읽는다.
     * */
    private List<SituationNumber> situationNumbers(String situation) {
        String text = PracticeGenerationResponseFormat.withoutMaterialNumbers(situation);
        List<SituationNumber> numbers = new ArrayList<>();

        Matcher matcher = NUMBER_CHUNK.matcher(text);
        while (matcher.find()) {
            if (!PLAIN_NUMBER.matcher(matcher.group()).matches()) {
                continue;
            }
            int before = matcher.start() - 1;
            boolean negative = before >= 0 && (text.charAt(before) == '-' || text.charAt(before) == '−')
                    && (before == 0 || !Character.isLetterOrDigit(text.charAt(before - 1)));

            // 표에서는 숫자와 % 사이를 탭으로 띄우기도 한다. 같은 줄의 빈칸과 탭만 건너뛰고, 줄이 바뀌면 다른 값으로 본다.
            int after = matcher.end();
            while (after < text.length() && (text.charAt(after) == ' ' || text.charAt(after) == '\t')) {
                after++;
            }
            boolean percent = after < text.length() && text.charAt(after) == '%';

            numbers.add(new SituationNumber(new BigDecimal(matcher.group().replace(",", "")), negative, percent));
        }
        return numbers;
    }

    private void reviewFormula(PracticeFormula formula, List<SituationNumber> situationNumbers, Set<BigDecimal> derived,
                               List<String> reasons) {
        if (!formula.holds()) {
            reasons.add("계산식이 맞지 않습니다: " + formula.line()
                    + " (왼쪽 " + plain(formula.left()) + ", 오른쪽 " + plain(formula.right()) + ")");
        }

        List<String> missingNumbers = missingNumbers(formula, situationNumbers, derived).stream()
                .map(Literal::text)
                .distinct()
                .toList();

        if (!missingNumbers.isEmpty()) {
            reasons.add("계산식의 숫자 " + String.join(", ", missingNumbers) + "가 문제 자료에 없습니다: " + formula.line());
        } else if (formula.numbers().stream().noneMatch(number -> isSupported(number, situationNumbers, derived))) {
            // "60 * 24 > 7 * 12"처럼 단위 환산 숫자라서 봐준 숫자만 쓴 식은 자료의 숫자 관계를 하나도 확인하지 않는다.
            reasons.add("계산식에 문제 자료의 숫자가 하나도 없습니다: " + formula.line());
        }
    }

    private String plain(BigDecimal value) {
        return value.round(new MathContext(10)).stripTrailingZeros().toPlainString();
    }
}
