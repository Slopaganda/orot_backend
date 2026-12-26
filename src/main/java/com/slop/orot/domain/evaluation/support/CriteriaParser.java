package com.slop.orot.domain.evaluation.support;

import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * [EVAL-003] 기업이 쓴 평가 기준을 제목으로 세 덩어리(필수, 탈락, 애매할 때 지침)로 나눈다.
 * 제목은 문제 등록 화면의 가이드 틀과 같다.
 * "통과하려면 꼭 포함돼야 해요" 아래는 필수, "이런 내용이 있으면 탈락이에요" 아래는 탈락,
 * "애매할 땐 이렇게 봐 주세요" 아래는 판정 지침이다.
 * 줄 단위로 항목을 쪼개지 않고 덩어리 원문을 그대로 넘겨 평가 모델이 덩어리마다 한 번씩 판정하게 한다.
 * 제목 앞의 글과 제목이 하나도 없는 기준은 모두 필수로 본다.
 * 제목 줄에 "통과하려면 꼭 포함돼야 해요: 원인 분석"처럼 콜론 뒤 내용이 있으면 그것도 덩어리에 넣는다.
 * */
@Component
public class CriteriaParser {

    private enum Section { REQUIRED, DISQUALIFYING, GUIDELINE }

    // 제목 줄을 알아보려고 지우는 마크다운 제목·목록 기호와 굵게 표시
    private static final Pattern HEADING = Pattern.compile("^#+\\s*");
    private static final Pattern BULLET = Pattern.compile("^(?:[-*•·▪◦]|\\d+[.)]|[①-⑳])(?:\\s+|$)");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");

    // 제목으로 인정하는 문구. 문제 등록 화면(RubricStep)의 가이드 틀 제목과 같아야 한다.
    // 공백과 문장부호를 뺀 줄이 이 중 하나와 정확히 같을 때만 제목으로 본다.
    // 접두어로 찾으면 "탈락 위험 설명" 같은 짧은 내용을 제목으로 잘못 읽는다.
    private static final Map<String, Section> HEADERS = Map.of(
            "통과하려면꼭포함돼야해요", Section.REQUIRED,
            "이런내용이있으면탈락이에요", Section.DISQUALIFYING,
            "애매할땐이렇게봐주세요", Section.GUIDELINE);

    public EvaluationCriteria parse(String criteria) {
        EvaluationCriteria blocks = split(criteria);
        // 제목만 있고 판정할 내용이 없으면 기호만 있는 줄을 뺀 기준 전체를 필수로 본다. 기호만 있으면 비워 둔다.
        if (blocks.required().isEmpty() && blocks.disqualifying().isEmpty()) {
            return new EvaluationCriteria(withoutBulletOnlyLines(criteria), blocks.disqualifying(), blocks.guidelines());
        }
        return blocks;
    }

    /**
     * 필수 덩어리("통과하려면 꼭 포함돼야 해요")에 기업이 쓴 내용이 있는지 확인한다. 문제를 게시하기 전에 쓴다.
     * parse는 내용이 없으면 제목을 필수로 되살리므로, 빈 가이드 틀은 parse 결과로 걸러지지 않는다.
     *
     * @param criteria 기업이 쓴 평가 기준
     * @return 필수 덩어리에 글자나 숫자가 하나라도 있으면 true. 제목과 기호뿐이면 false
     * */
    public boolean hasRequiredContent(String criteria) {
        return split(criteria).required().codePoints().anyMatch(Character::isLetterOrDigit);
    }

    // 제목을 보고 세 덩어리로 나눈다. 내용이 없는 덩어리는 빈 문자열로 둔다.
    private static EvaluationCriteria split(String criteria) {
        Map<Section, StringBuilder> blocks = new EnumMap<>(Section.class);
        for (Section s : Section.values()) {
            blocks.put(s, new StringBuilder());
        }
        Section section = Section.REQUIRED;

        for (String line : withoutBulletOnlyLines(criteria).split("\n")) {
            int colon = line.indexOf(':');
            Section header = headerOf(colon >= 0 ? line.substring(0, colon) : line);
            if (header != null) {
                section = header;
                line = colon >= 0 ? line.substring(colon + 1).strip() : "";
                if (line.isEmpty()) {
                    continue;
                }
            }
            blocks.get(section).append(line).append('\n');
        }

        return new EvaluationCriteria(
                blocks.get(Section.REQUIRED).toString().strip(),
                blocks.get(Section.DISQUALIFYING).toString().strip(),
                blocks.get(Section.GUIDELINE).toString().strip());
    }

    // 가이드 틀의 빈 "-"처럼 기호만 있는 줄과 빈 줄을 뺀다.
    private static String withoutBulletOnlyLines(String criteria) {
        return Arrays.stream((criteria == null ? "" : criteria).split("\\R"))
                .map(String::strip)
                .filter(line -> !BULLET.matcher(line).replaceFirst("").isBlank())
                .collect(Collectors.joining("\n"));
    }

    private static Section headerOf(String head) {
        String text = BOLD.matcher(HEADING.matcher(head.strip()).replaceFirst("")).replaceAll("$1");
        return HEADERS.get(text.replaceAll("[\\s\\p{Punct}]", ""));
    }
}
