package com.slop.orot.domain.evaluation.support;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * [EVAL-003] 기업이 쓴 평가 기준을 줄 단위 항목으로 나눈다.
 * "꼭 포함돼야 해요" 아래 줄은 필수 항목, "탈락이에요" 아래 줄은 탈락 항목, "애매할 땐" 아래 줄은 판정 지침이다.
 * 제목 앞의 줄과 제목이 하나도 없는 기준은 모두 필수 항목으로 본다.
 * 제목 줄에 "꼭 포함돼야 해요: 원인 분석"처럼 콜론 뒤 내용이 있으면 그것도 항목으로 넣는다.
 * */
@Component
public class CriteriaParser {

    private enum Section { REQUIRED, DISQUALIFYING, GUIDELINE }

    // 목록 기호(-, *, •, 1., 1), ①)와 마크다운 강조·제목 기호를 지운다.
    // 기호 뒤에 공백이 있을 때만 목록으로 본다. "1.5초", "-1 이상"의 숫자는 그대로 둔다.
    private static final Pattern BULLET = Pattern.compile("^(?:[-*•·▪◦]|\\d+[.)]|[①-⑳])\\s+");
    private static final Pattern HEADING = Pattern.compile("^#+\\s*");
    // 짝이 맞는 **굵게**만 푼다. "__init__" 같은 식별자와 `코드` 구간은 건드리지 않는다.
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");

    public EvaluationCriteria parse(String criteria) {
        List<String> required = new ArrayList<>();
        List<String> disqualifying = new ArrayList<>();
        List<String> guidelines = new ArrayList<>();
        Section section = Section.REQUIRED;

        for (String rawLine : (criteria == null ? "" : criteria).split("\\R")) {
            String line = clean(rawLine);
            if (line.isEmpty()) {
                continue;
            }
            int colon = line.indexOf(':');
            String head = colon >= 0 ? line.substring(0, colon).trim() : line;
            Section header = headerOf(head);
            if (header != null) {
                section = header;
                line = colon >= 0 ? clean(line.substring(colon + 1)) : "";
                if (line.isEmpty()) {
                    continue;
                }
            }
            switch (section) {
                case REQUIRED -> required.add(line);
                case DISQUALIFYING -> disqualifying.add(line);
                case GUIDELINE -> guidelines.add(line);
            }
        }
        // 제목만 있고 항목이 없으면 판정할 것이 없으므로, 기준 전체를 필수 항목 하나로 본다.
        if (required.isEmpty() && disqualifying.isEmpty() && StringUtils.hasText(criteria)) {
            required.add(criteria.strip());
        }
        return new EvaluationCriteria(List.copyOf(required), List.copyOf(disqualifying), List.copyOf(guidelines));
    }

    // 제목으로 인정하는 문구. 공백과 문장부호를 뺀 줄이 이 중 하나와 정확히 같을 때만 제목으로 본다.
    // 접두어로 찾으면 "탈락 위험 설명" 같은 짧은 항목을 제목으로 잘못 읽는다.
    private static final Map<String, Section> HEADERS = Map.ofEntries(
            Map.entry("꼭포함돼야해요", Section.REQUIRED),
            Map.entry("꼭포함되어야해요", Section.REQUIRED),
            Map.entry("꼭포함", Section.REQUIRED),
            Map.entry("필수", Section.REQUIRED),
            Map.entry("필수항목", Section.REQUIRED),
            Map.entry("필수조건", Section.REQUIRED),
            Map.entry("탈락이에요", Section.DISQUALIFYING),
            Map.entry("탈락", Section.DISQUALIFYING),
            Map.entry("탈락조건", Section.DISQUALIFYING),
            Map.entry("탈락기준", Section.DISQUALIFYING),
            Map.entry("탈락항목", Section.DISQUALIFYING),
            Map.entry("애매할땐", Section.GUIDELINE),
            Map.entry("애매할때", Section.GUIDELINE),
            Map.entry("애매할때는", Section.GUIDELINE),
            Map.entry("애매한경우", Section.GUIDELINE));

    private static Section headerOf(String head) {
        return HEADERS.get(head.replaceAll("[\\s\\p{Punct}]", ""));
    }

    private static String clean(String line) {
        String trimmed = stripBold(HEADING.matcher(line.trim()).replaceFirst("")).trim();
        trimmed = BULLET.matcher(trimmed).replaceFirst("").trim();
        return StringUtils.hasText(trimmed) ? trimmed : "";
    }

    // 백틱으로 나눠 코드 구간(홀수 번째)은 그대로 두고, 나머지에서만 굵게 표시를 지운다.
    private static String stripBold(String line) {
        String[] parts = line.split("`", -1);
        for (int i = 0; i < parts.length; i += 2) {
            parts[i] = BOLD.matcher(parts[i]).replaceAll("$1");
        }
        return String.join("`", parts);
    }
}
