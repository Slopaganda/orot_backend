package com.slop.orot.domain.practice.support;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM이 문제를 만들면서 적은 계산식 한 줄을 읽고 직접 계산한다.
 * 한 줄은 "왼쪽 식 관계 오른쪽 식" 모양이다. 예: "150,000 - 10,000 != 130,000", "84 > 200"
 * 식에는 숫자, 사칙연산(+ - * / × ÷), 괄호, %만 쓴다. 숫자 바로 뒤의 단위(원, ms, 건 등)는 무시한다.
 * 계산은 LLM이 아니라 여기서 한다. LLM은 계산 결과를 자주 틀린다.
 *
 * @param line 계산식 한 줄
 * @param left 왼쪽 값. 나눗셈이 끝나지 않으면 34자리까지만 담는다
 * @param relation 관계 기호 (=, !=, >, <, >=, <=)
 * @param right 오른쪽 값. 왼쪽과 같다
 * @param order 왼쪽과 오른쪽을 정확히 비교한 결과. 왼쪽이 크면 양수, 같으면 0, 작으면 음수
 * @param equal =로 적어도 되는지. 한쪽이 반올림해서 적은 숫자면 반올림한 값이 같은지 본다
 * @param leftNumbers 왼쪽 식에 쓴 숫자
 * @param rightNumbers 오른쪽 식에 쓴 숫자
 * */
public record PracticeFormula(
        String line,
        BigDecimal left,
        String relation,
        BigDecimal right,
        int order,
        boolean equal,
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
            return percent ? value.movePointLeft(2) : value;
        }

        private Literal asScaling() {
            return new Literal(text, magnitude, negative, percent, true);
        }

        private Literal asPercent() {
            return new Literal(text + "%", magnitude, negative, true, scaling);
        }
    }

    private static final Pattern RELATION = Pattern.compile("!=|>=|<=|≠|≥|≤|==|=|>|<");
    private static final Pattern UNIT_AFTER_NUMBER = Pattern.compile("(?<=[\\d%])\\s*[가-힣A-Za-z]+");
    private static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?");
    // 괄호와 앞에 붙은 마이너스를 이만큼까지만 겹쳐 쓸 수 있다. 자료 속 계산식은 몇 겹이면 충분하다.
    // 이 한도가 없으면 아주 깊은 식에서 서버가 StackOverflowError로 멈춘다.
    private static final int MAX_DEPTH = 50;
    // 자료 속 계산식 한 줄은 이보다 훨씬 짧다. 자릿수를 끊지 않고 계산하므로 아주 긴 식이 계산을 오래 붙잡지 못하게 길이를 막는다.
    private static final int MAX_LINE_LENGTH = 500;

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
        if (line.strip().length() > MAX_LINE_LENGTH) {
            throw new IllegalArgumentException("계산식 한 줄이 " + MAX_LINE_LENGTH + "자를 넘습니다.");
        }
        // 계산식은 한 줄에 하나씩 이어 붙여 저장한다. 식 안에 줄바꿈이 있으면 식 하나가 두 줄로 저장된다.
        if (line.strip().contains("\n") || line.strip().contains("\r")) {
            throw new IllegalArgumentException("계산식 하나는 줄을 바꾸지 않고 한 줄에 씁니다: " + line.strip());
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
        Fraction left = leftParser.parseAll();
        Fraction right = rightParser.parseAll();

        return new PracticeFormula(line.strip(), left.toDecimal(), relation, right.toDecimal(),
                left.compareTo(right), isEqual(leftParser, rightParser, left, right),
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
     * =, !=는 반올림 차이를 허용한다. 한쪽이 숫자 하나뿐이고 반대쪽에 곱셈·나눗셈이 있으면 그 숫자의 소수 자릿수로 반올림해 비교한다.
     * (33.3과 100/3은 같다) 덧셈·뺄셈만 한 결과는 정확히 같아야 한다. (1.4 + 1.4 = 3은 틀린 식이다)
     * 양쪽이 모두 계산식이면 정확히 같아야 한다.
     * >, <, >=, <=는 계산한 값을 그대로 비교한다. 크기 비교에 반올림 차이를 허용하면 "10 / 3 <= 3"이 맞는 식이 된다.
     *
     * @return 관계가 맞으면 true
     * */
    public boolean holds() {
        return switch (relation) {
            case "=" -> equal;
            case "!=" -> !equal;
            case ">" -> order > 0;
            case "<" -> order < 0;
            case ">=" -> order >= 0;
            case "<=" -> order <= 0;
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

    // 두 값을 =로 적어도 되는지 본다.
    // - 양쪽이 모두 숫자 하나면 계산할 것이 없으므로 정확히 같아야 한다. (1000000000과 1000000001은 다르다)
    // - 한쪽만 숫자 하나면, 다른 쪽 계산 결과를 그 숫자의 소수 자릿수로 반올림해 비교한다. (100 / 3 = 33.3)
    //   정확히 반이면 올린다. 1 / 8은 12.5%이므로 13%만 맞고 12%는 틀리다.
    //   다른 쪽에 곱셈이나 나눗셈이 있을 때만이다. 덧셈·뺄셈만 한 결과는 소수 자리가 늘지 않아 반올림해서 적을 일이 없다.
    //   반올림을 허용하면 "1.4 + 1.4 = 3", "38.2 + 41.5 = 80" 같은 틀린 합계가 통과한다.
    // - 양쪽이 모두 계산식이면 정확히 같아야 한다.
    private static boolean isEqual(Parser leftParser, Parser rightParser, Fraction left, Fraction right) {
        boolean leftSingle = leftParser.singleNumberScale >= 0;
        boolean rightSingle = rightParser.singleNumberScale >= 0;

        if (leftSingle == rightSingle) {
            return left.compareTo(right) == 0;
        }

        Parser computedParser = leftSingle ? rightParser : leftParser;
        if (!computedParser.multipliedOrDivided) {
            return left.compareTo(right) == 0;
        }

        Fraction computed = leftSingle ? right : left;
        Fraction written = leftSingle ? left : right;
        int scale = leftSingle ? leftParser.singleNumberScale : rightParser.singleNumberScale;
        return computed.round(scale).compareTo(written.round(scale)) == 0;
    }

    /**
     * 분수로 담은 값. 나눗셈도 자릿수를 끊지 않아서 "1 / 3 * 3"이 0.999...가 아니라 정확히 1이 된다.
     * 식 한 줄의 길이를 막아 두어(MAX_LINE_LENGTH) 약분하지 않아도 분자와 분모가 크게 길어지지 않는다.
     *
     * @param numerator 분자. 부호는 여기에만 둔다
     * @param denominator 분모. 언제나 0보다 크다
     * */
    private record Fraction(BigInteger numerator, BigInteger denominator) implements Comparable<Fraction> {

        private static Fraction of(BigDecimal value) {
            return new Fraction(value.unscaledValue(), BigInteger.TEN.pow(value.scale()));
        }

        private Fraction add(Fraction other) {
            return new Fraction(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
                    denominator.multiply(other.denominator));
        }

        private Fraction negate() {
            return new Fraction(numerator.negate(), denominator);
        }

        private Fraction multiply(Fraction other) {
            return new Fraction(numerator.multiply(other.numerator), denominator.multiply(other.denominator));
        }

        private Fraction divide(Fraction other) {
            BigInteger top = numerator.multiply(other.denominator);
            BigInteger bottom = denominator.multiply(other.numerator);
            return bottom.signum() < 0 ? new Fraction(top.negate(), bottom.negate()) : new Fraction(top, bottom);
        }

        private boolean isZero() {
            return numerator.signum() == 0;
        }

        private BigDecimal round(int scale) {
            return new BigDecimal(numerator).divide(new BigDecimal(denominator), scale, RoundingMode.HALF_UP);
        }

        // 검수 사유에 보여 줄 값. 소수로 딱 떨어지면 그대로, 아니면 34자리에서 끊는다. 비교에는 쓰지 않는다.
        private BigDecimal toDecimal() {
            try {
                return new BigDecimal(numerator).divide(new BigDecimal(denominator));
            } catch (ArithmeticException e) {
                return new BigDecimal(numerator).divide(new BigDecimal(denominator), MathContext.DECIMAL128);
            }
        }

        @Override
        public int compareTo(Fraction other) {
            return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator));
        }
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
        // 숫자 하나에 합치지 못한, 괄호 뒤 %의 개수 ("(50%)%"는 1)
        private int groupPercents;
        // 곱셈이나 나눗셈을 한 번이라도 했는지. 곱하거나 나눈 결과만 소수 자리가 늘어 반올림해서 적을 수 있다
        private boolean multipliedOrDivided;

        private Parser(String text, String line) {
            this.text = text;
            this.line = line;
        }

        private Fraction parseAll() {
            skipSpaces();
            Fraction value = parseExpression();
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

        private Fraction parseExpression() {
            Fraction value = parseTerm();
            while (true) {
                skipSpaces();
                if (consume('+')) {
                    value = value.add(parseTerm());
                } else if (consume('-') || consume('−')) {
                    value = value.add(parseTerm().negate());
                } else {
                    return value;
                }
            }
        }

        private Fraction parseTerm() {
            List<Integer> literals = new ArrayList<>();
            boolean scaled = false;

            Fraction value = parseFactor();
            literals.add(lastLiteral);
            while (true) {
                skipSpaces();
                if (consume('*') || consume('×')) {
                    value = value.multiply(parseFactor());
                } else if (consume('/') || consume('÷')) {
                    Fraction divisor = parseFactor();
                    if (divisor.isZero()) {
                        throw error("0으로 나눌 수 없습니다");
                    }
                    value = value.divide(divisor);
                } else {
                    break;
                }
                scaled = true;
                multipliedOrDivided = true;
                literals.add(lastLiteral);
            }

            // 곱셈·나눗셈에 바로 쓰인 숫자에 표시를 남긴다. 괄호 안의 숫자는 표시하지 않는다.
            if (scaled) {
                literals.stream().filter(index -> index >= 0)
                        .forEach(index -> numbers.set(index, numbers.get(index).asScaling()));
            }
            return value;
        }

        private Fraction parseFactor() {
            lastLiteral = -1;
            skipSpaces();
            if (consume('-') || consume('−')) {
                skipSpaces();
                // "-72,000"처럼 숫자 바로 앞의 마이너스는 숫자의 부호다. 자료와 대조할 때 부호까지 본다.
                if (startsWithNumber()) {
                    return readNumber(true);
                }
                enter();
                Fraction value = parseFactor().negate();
                depth--;
                lastLiteral = -1;
                return value;
            }

            if (consume('(')) {
                enter();
                int first = numbers.size();
                Fraction value = parseExpression();
                depth--;
                skipSpaces();
                if (!consume(')')) {
                    throw error("닫는 괄호가 없습니다");
                }
                // "(1,000)"처럼 숫자 하나만 감싼 괄호는 없는 것과 같다. 그 숫자의 자리를 남겨 환산 숫자인지 가릴 수 있게 한다.
                // "(500 + 500)"이나 "(-(5))"는 안에서 계산을 했으므로 숫자 하나로 보지 않는다.
                if (numbers.size() != first + 1) {
                    lastLiteral = -1;
                }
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

        private Fraction readNumber(boolean negative) {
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

            return Fraction.of(literal.value());
        }

        private Fraction percent(Fraction value) {
            skipSpaces();
            if (!consume('%')) {
                return value;
            }
            // "(33.3)%"는 "33.3%"와 같다. 이미 %가 붙은 숫자나 계산이 든 괄호면 숫자 하나의 %로 볼 수 없다.
            if (lastLiteral >= 0 && !numbers.get(lastLiteral).percent()) {
                numbers.set(lastLiteral, numbers.get(lastLiteral).asPercent());
            } else {
                groupPercents++;
                lastLiteral = -1;
            }
            return value.divide(Fraction.of(BigDecimal.valueOf(100)));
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
