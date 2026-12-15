package com.slop.orot.domain.evaluation.support;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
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
    private static final Pattern BULLET = Pattern.compile("^(?:[-*•·▪◦]|\\d+[.)]|[①-⑳])\\s*");
    private static final Pattern MARKUP = Pattern.compile("^#+\\s*|\\*\\*|__");
    // 제목으로 볼 줄의 최대 길이(콜론 앞부분, 공백 제외)
    private static final int MAX_HEADER_LENGTH = 12;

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

    // 템플릿 제목("꼭 포함돼야 해요", "탈락이에요", "애매할 땐")으로 시작하는 짧은 줄만 제목으로 본다.
    // "탈락"은 항목 문장에도 나올 수 있어 "탈락 조건"처럼 아주 짧을 때만 제목으로 본다.
    private static Section headerOf(String head) {
        String compact = head.replaceAll("\\s", "");
        if (compact.length() > MAX_HEADER_LENGTH) {
            return null;
        }
        if (compact.startsWith("꼭포함")) {
            return Section.REQUIRED;
        }
        if (compact.startsWith("탈락") && compact.length() <= 6) {
            return Section.DISQUALIFYING;
        }
        if (compact.startsWith("애매할")) {
            return Section.GUIDELINE;
        }
        return null;
    }

    private static String clean(String line) {
        String trimmed = MARKUP.matcher(line.trim()).replaceAll("").trim();
        trimmed = BULLET.matcher(trimmed).replaceFirst("").trim();
        return StringUtils.hasText(trimmed) ? trimmed : "";
    }
}
