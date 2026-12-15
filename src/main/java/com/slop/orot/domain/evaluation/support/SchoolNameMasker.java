package com.slop.orot.domain.evaluation.support;

import java.util.regex.Pattern;

/**
 * 기업에게 가는 평가 문장에서 학교 이름을 [가림]으로 바꾼다(블라인드 규칙).
 * 학교는 "OO대학교", "OO고등학교"처럼 모양이 정해져 있어 코드로 가린다. 이름은 모양이 없어 평가 프롬프트의 지시에 맡긴다.
 * */
public final class SchoolNameMasker {

    static final String MASK = "[가림]";

    // "서울대학교", "한빛 고등학교", "Seoul National University" 같은 모양
    private static final Pattern SCHOOL = Pattern.compile(
            "[가-힣A-Za-z0-9]+\\s?(?:대학교|대학원|고등학교|중학교|초등학교)"
                    + "|[A-Z][A-Za-z]*(?:\\s[A-Z][A-Za-z]*)*\\s(?:University|College)");

    private SchoolNameMasker() {
    }

    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return SCHOOL.matcher(text).replaceAll(MASK);
    }
}
