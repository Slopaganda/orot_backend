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
        List<Literal> leftNumbers,
        List<Literal> rightNumbers
) {

    /**
     * 식에 적힌 숫자 하나.
     *
     * @param text 식에 적힌 그대로의 글 (예: "-72,000", "37%")
     * @param magnitude 부호와 %를 뺀 크기 (예: 72000, 37)
     * @param negative 바로 앞에 마이너스를 붙여 썼는지
     * @param percent 바로 뒤에 %를 붙여 썼는지
     * @param scaling 곱셈·나눗셈에 바로 쓰였는지 ("x * 60"의 60). 단위 환산 숫자인지 가릴 때 쓴다
     * */
    public record Literal(String text, BigDecimal magnitude, boolean negative, boolean percent, boolean scaling) {

        /**
         * 계산에 쓰는 값. 부호와 %를 반영한다. (37%는 0.37)
         * */
        public BigDecimal value() {
            BigDecimal value = negative ? magnitude.negate() : magnitude;
            return percent ? value.divide(BigDecimal.valueOf(100), MATH_CONTEXT) : value;
        }

        private Literal asScaling() {
            return new Literal(text, magnitude, negative, percent, true);
        }
    }

    private static final MathContext MATH_CONTEXT = MathContext.DECIMAL64;
    private static final BigDecimal RELATIVE_TOLERANCE = new BigDecimal("1e-9");
    private static final Pattern RELATION = Pattern.compile("!=|>=|<=|≠|≥|≤|==|=|>|<");
    private static final Pattern UNIT_AFTER_NUMBER = Pattern.compile("(?<=[\\d%])\\s*[가-힣A-Za-z]+");
    private static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?");
    // 괄호와 앞에 붙은 마이너스를 이만큼까지만 겹쳐 쓸 수 있다. 자료 속 계산식은 몇 겹이면 충분하다.
    // 이 한도가 없으면 아주 깊은 식에서 서버가 StackOverflowError로 멈춘다.
    private static final int MAX_DEPTH = 50;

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

        // 단위는 빈칸으로 바꾼다. 그냥 지우면 "1ms2"가 "12"로 붙어 버린다. 빈칸이 남으면 연산 기호가 없는 식으로 거절된다.
        String expression = UNIT_AFTER_NUMBER.matcher(line.strip()).replaceAll(" ");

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

        return new PracticeFormula(line.strip(), left, relation, right,
                tolerance(leftParser, rightParser, left, right),
                List.copyOf(leftParser.numbers), List.copyOf(rightParser.numbers));
    }

    /**
     * 식에 쓴 숫자를 왼쪽부터 순서대로 돌려준다. 부호와 %도 함께 담는다.
     * */
    public List<Literal> numbers() {
        List<Literal> numbers = new ArrayList<>(leftNumbers);
        numbers.addAll(rightNumbers);
        return List.copyOf(numbers);
    }

    /**
     * 계산 결과가 적힌 관계를 지키는지 본다.
     * =, !=는 반올림 차이를 허용한다. 한쪽이 숫자 하나뿐이면 그 숫자의 소수 자릿수만큼이다. (33.3과 100/3은 같다)
     * 양쪽이 모두 계산식이면 나눗셈이 있을 때만 아주 작은 오차를 허용한다.
     * >, <, >=, <=는 계산한 값을 그대로 비교한다. 크기 비교에 반올림 차이를 허용하면 "10 / 3 <= 3"이 맞는 식이 된다.
     *
     * @return 관계가 맞으면 true
     * */
    public boolean holds() {
        boolean equal = left.subtract(right).abs().compareTo(tolerance) <= 0;
        int compared = left.compareTo(right);

        return switch (relation) {
            case "=" -> equal;
            case "!=" -> !equal;
            case ">" -> compared > 0;
            case "<" -> compared < 0;
            case ">=" -> compared >= 0;
            case "<=" -> compared <= 0;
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

    // 같다고 볼 차이를 정한다.
    // - 양쪽이 모두 숫자 하나면 계산할 것이 없으므로 정확히 같아야 한다. (1000000000과 1000000001은 다르다)
    // - 한쪽만 숫자 하나면, 다른 쪽 계산 결과를 그 숫자의 소수 자릿수로 반올림한 차이까지 허용한다. (100 / 3 = 33.3)
    // - 양쪽이 모두 계산식이면 나눗셈의 아주 작은 오차만 허용한다. 나눗셈이 없으면 오차가 생기지 않으므로 정확히 같아야 한다.
    //   (1,000,000,000 + 1과 500,000,000 * 2는 다르다. 큰 수에 비율로 오차를 허용하면 1 차이가 묻힌다)
    private static BigDecimal tolerance(Parser leftParser, Parser rightParser, BigDecimal left, BigDecimal right) {
        boolean leftSingle = leftParser.singleNumberScale >= 0;
        boolean rightSingle = rightParser.singleNumberScale >= 0;

        if (leftSingle && rightSingle) {
            return BigDecimal.ZERO;
        }
        if (leftSingle || rightSingle) {
            int scale = leftSingle ? leftParser.singleNumberScale : rightParser.singleNumberScale;
            return BigDecimal.ONE.movePointLeft(scale).divide(BigDecimal.TWO);
        }
        if (!leftParser.divided && !rightParser.divided) {
            return BigDecimal.ZERO;
        }
        return left.abs().max(right.abs()).max(BigDecimal.ONE).multiply(RELATIVE_TOLERANCE);
    }

    // 식 = 항 ((+|-) 항)*, 항 = 인수 ((*|/) 인수)*, 인수 = -인수 | 숫자% | (식)
    private static final class Parser {

        private final String text;
        private final String line;
        private final List<Literal> numbers = new ArrayList<>();
        // 방금 읽은 인수가 숫자 하나였으면 그 숫자의 numbers 속 자리, 아니면 -1
        private int lastLiteral = -1;
        private int position;
        // 지금 몇 겹의 괄호·마이너스 안에 있는지
        private int depth;
        // 식이 숫자 하나뿐이면 그 숫자의 소수 자릿수, 아니면 -1
        private int singleNumberScale = -1;
        // 괄호 뒤에 붙은 %의 개수 ("(33.3)%"는 1)
        private int groupPercents;
        // 나눗셈을 한 번이라도 했는지. 나눗셈만 계산 결과에 오차를 남긴다
        private boolean divided;

        private Parser(String text, String line) {
            this.text = text;
            this.line = line;
        }

        private BigDecimal parseAll() {
            skipSpaces();
            BigDecimal value = parseExpression();
            skipSpaces();

            if (position < text.length()) {
                throw error("읽을 수 없는 글자 '" + text.charAt(position) + "'");
            }

            // 숫자가 하나뿐이면 연산이 없는 식이다. "-15", "(15)", "33.3%"처럼 부호, 괄호, %만 붙은 숫자도 숫자 하나로 본다.
            // 글자 모양으로 가리면 괄호로 감싼 숫자가 계산식으로 분류되어 "(1000000000) = (1000000001)"이 같은 값이 된다.
            // %가 붙은 숫자는 100분의 1이므로 소수 자릿수에 2를 더한다. (33.3%는 0.333, 100 / 3 = 33.3%도 반올림으로 인정한다)
            if (numbers.size() == 1) {
                Literal literal = numbers.get(0);
                int percents = (literal.percent() ? 1 : 0) + groupPercents;
                singleNumberScale = Math.max(literal.magnitude().scale(), 0) + 2 * percents;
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
            List<Integer> literals = new ArrayList<>();
            boolean scaled = false;

            BigDecimal value = parseFactor();
            literals.add(lastLiteral);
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
                    divided = true;
                } else {
                    break;
                }
                scaled = true;
                literals.add(lastLiteral);
            }

            // 곱셈·나눗셈에 바로 쓰인 숫자에 표시를 남긴다. 괄호 안의 숫자는 표시하지 않는다.
            if (scaled) {
                literals.stream().filter(index -> index >= 0)
                        .forEach(index -> numbers.set(index, numbers.get(index).asScaling()));
            }
            return value;
        }

        private BigDecimal parseFactor() {
            lastLiteral = -1;
            skipSpaces();
            if (consume('-') || consume('−')) {
                skipSpaces();
                // "-72,000"처럼 숫자 바로 앞의 마이너스는 숫자의 부호다. 자료와 대조할 때 부호까지 본다.
                if (startsWithNumber()) {
                    return readNumber(true);
                }
                enter();
                BigDecimal value = parseFactor().negate();
                depth--;
                lastLiteral = -1;
                return value;
            }

            if (consume('(')) {
                enter();
                BigDecimal value = parseExpression();
                depth--;
                skipSpaces();
                if (!consume(')')) {
                    throw error("닫는 괄호가 없습니다");
                }
                lastLiteral = -1;
                return percent(value);
            }

            if (!startsWithNumber()) {
                throw error(position < text.length() ? "숫자가 있어야 할 자리에 '" + text.charAt(position) + "'" : "식이 끝났습니다");
            }

            return readNumber(false);
        }

        private void enter() {
            if (++depth > MAX_DEPTH) {
                throw error("괄호나 마이너스가 " + MAX_DEPTH + "겹을 넘습니다");
            }
        }

        private boolean startsWithNumber() {
            Matcher matcher = NUMBER.matcher(text);
            matcher.region(position, text.length());
            return matcher.lookingAt();
        }

        private BigDecimal readNumber(boolean negative) {
            Matcher matcher = NUMBER.matcher(text);
            matcher.region(position, text.length());
            matcher.lookingAt();
            position = matcher.end();
            String digits = matcher.group();

            skipSpaces();
            boolean percent = consume('%');

            // "37%"는 %까지 담는다. 자료와 대조할 때 "37건"이 "37%"의 근거가 되지 않게 한다.
            Literal literal = new Literal((negative ? "-" : "") + digits + (percent ? "%" : ""),
                    new BigDecimal(digits.replace(",", "")), negative, percent, false);
            lastLiteral = numbers.size();
            numbers.add(literal);

            return literal.value();
        }

        private BigDecimal percent(BigDecimal value) {
            skipSpaces();
            if (!consume('%')) {
                return value;
            }
            groupPercents++;
            return value.divide(BigDecimal.valueOf(100), MATH_CONTEXT);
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
