package com.slop.orot.domain.practice.support;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM이 문제를 만들면서 적은 계산식 한 줄을 읽고 직접 계산한다.
 * 한 줄은 "왼쪽 식 관계 오른쪽 식" 모양이다. 예: "150,000 - 10,000 != 130,000", "84 > 200"
 * 식에는 숫자, 사칙연산(+ - * / × ÷), 괄호, %만 쓴다. 숫자 바로 뒤의 단위(원, ms, 건 등)는 무시한다.
 * 계산은 LLM이 아니라 여기서 한다. LLM은 계산 결과를 자주 틀린다.
 * */
public record PracticeFormula(
        String line,
        BigDecimal left,
        String relation,
        BigDecimal right,
        BigDecimal tolerance,
        List<String> numbers
) {

    private static final MathContext MATH_CONTEXT = MathContext.DECIMAL64;
    private static final BigDecimal RELATIVE_TOLERANCE = new BigDecimal("1e-9");
    private static final Pattern RELATION = Pattern.compile("!=|>=|<=|≠|≥|≤|==|=|>|<");
    private static final Pattern UNIT_AFTER_NUMBER = Pattern.compile("(?<=[\\d%])\\s*[가-힣A-Za-z]+");
    private static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?");

    /**
     * 계산식 한 줄을 읽고 양쪽을 계산한다.
     *
     * @param line 계산식 한 줄
     * @return 계산한 양쪽 값과 관계
     * @throws IllegalArgumentException 관계 기호가 하나가 아니거나, 식을 읽을 수 없거나, 0으로 나눌 때
     * */
    public static PracticeFormula parse(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("계산식이 비어 있습니다.");
        }

        String expression = UNIT_AFTER_NUMBER.matcher(line.strip()).replaceAll("");

        Matcher relationMatcher = RELATION.matcher(expression);
        if (!relationMatcher.find()) {
            throw new IllegalArgumentException("계산식에 =, !=, >, < 같은 관계 기호가 없습니다: " + line);
        }

        String relation = normalizeRelation(relationMatcher.group());
        String leftText = expression.substring(0, relationMatcher.start());
        String rightText = expression.substring(relationMatcher.end());

        if (RELATION.matcher(rightText).find()) {
            throw new IllegalArgumentException("계산식 한 줄에는 관계 기호를 하나만 씁니다: " + line);
        }

        Parser leftParser = new Parser(leftText, line);
        Parser rightParser = new Parser(rightText, line);
        BigDecimal left = leftParser.parseAll();
        BigDecimal right = rightParser.parseAll();

        List<String> numbers = new ArrayList<>(leftParser.numbers);
        numbers.addAll(rightParser.numbers);

        return new PracticeFormula(line.strip(), left, relation, right,
                tolerance(leftParser, rightParser, left, right), List.copyOf(numbers));
    }

    /**
     * 계산 결과가 적힌 관계를 지키는지 본다.
     * 한쪽이 숫자 하나뿐이면 그 숫자의 소수 자릿수만큼 반올림 차이를 허용한다. (33.3과 100/3은 같다)
     *
     * @return 관계가 맞으면 true
     * */
    public boolean holds() {
        boolean equal = left.subtract(right).abs().compareTo(tolerance) <= 0;
        int compared = left.compareTo(right);

        return switch (relation) {
            case "=" -> equal;
            case "!=" -> !equal;
            case ">" -> !equal && compared > 0;
            case "<" -> !equal && compared < 0;
            case ">=" -> equal || compared > 0;
            case "<=" -> equal || compared < 0;
            default -> throw new IllegalStateException("알 수 없는 관계 기호: " + relation);
        };
    }

    private static String normalizeRelation(String relation) {
        return switch (relation) {
            case "==" -> "=";
            case "≠" -> "!=";
            case "≥" -> ">=";
            case "≤" -> "<=";
            default -> relation;
        };
    }

    private static BigDecimal tolerance(Parser leftParser, Parser rightParser, BigDecimal left, BigDecimal right) {
        BigDecimal tolerance = left.abs().max(right.abs()).max(BigDecimal.ONE).multiply(RELATIVE_TOLERANCE);

        for (Parser parser : List.of(leftParser, rightParser)) {
            if (parser.singleNumberScale >= 0) {
                tolerance = tolerance.max(BigDecimal.ONE.movePointLeft(parser.singleNumberScale).divide(BigDecimal.TWO));
            }
        }

        return tolerance;
    }

    // 식 = 항 ((+|-) 항)*, 항 = 인수 ((*|/) 인수)*, 인수 = -인수 | 숫자% | (식)
    private static final class Parser {

        private final String text;
        private final String line;
        private final List<String> numbers = new ArrayList<>();
        private int position;
        // 식이 숫자 하나뿐이면 그 숫자의 소수 자릿수, 아니면 -1
        private int singleNumberScale = -1;

        private Parser(String text, String line) {
            this.text = text;
            this.line = line;
        }

        private BigDecimal parseAll() {
            skipSpaces();
            int start = position;
            BigDecimal value = parseExpression();
            skipSpaces();

            if (position < text.length()) {
                throw error("읽을 수 없는 글자 '" + text.charAt(position) + "'");
            }

            String whole = text.substring(start).strip();
            if (numbers.size() == 1 && NUMBER.matcher(whole).matches()) {
                singleNumberScale = Math.max(new BigDecimal(whole.replace(",", "")).scale(), 0);
            }

            return value;
        }

        private BigDecimal parseExpression() {
            BigDecimal value = parseTerm();
            while (true) {
                skipSpaces();
                if (consume('+')) {
                    value = value.add(parseTerm(), MATH_CONTEXT);
                } else if (consume('-') || consume('−')) {
                    value = value.subtract(parseTerm(), MATH_CONTEXT);
                } else {
                    return value;
                }
            }
        }

        private BigDecimal parseTerm() {
            BigDecimal value = parseFactor();
            while (true) {
                skipSpaces();
                if (consume('*') || consume('×')) {
                    value = value.multiply(parseFactor(), MATH_CONTEXT);
                } else if (consume('/') || consume('÷')) {
                    BigDecimal divisor = parseFactor();
                    if (divisor.signum() == 0) {
                        throw error("0으로 나눌 수 없습니다");
                    }
                    value = value.divide(divisor, MATH_CONTEXT);
                } else {
                    return value;
                }
            }
        }

        private BigDecimal parseFactor() {
            skipSpaces();
            if (consume('-') || consume('−')) {
                return parseFactor().negate();
            }

            if (consume('(')) {
                BigDecimal value = parseExpression();
                skipSpaces();
                if (!consume(')')) {
                    throw error("닫는 괄호가 없습니다");
                }
                return percent(value);
            }

            Matcher matcher = NUMBER.matcher(text);
            matcher.region(position, text.length());
            if (!matcher.lookingAt()) {
                throw error(position < text.length() ? "숫자가 있어야 할 자리에 '" + text.charAt(position) + "'" : "식이 끝났습니다");
            }

            numbers.add(matcher.group());
            position = matcher.end();

            return percent(new BigDecimal(matcher.group().replace(",", "")));
        }

        private BigDecimal percent(BigDecimal value) {
            skipSpaces();
            return consume('%') ? value.divide(BigDecimal.valueOf(100), MATH_CONTEXT) : value;
        }

        private boolean consume(char expected) {
            if (position < text.length() && text.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void skipSpaces() {
            while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
                position++;
            }
        }

        private IllegalArgumentException error(String reason) {
            return new IllegalArgumentException("계산식을 읽을 수 없습니다(" + reason + "): " + line);
        }
    }
}
