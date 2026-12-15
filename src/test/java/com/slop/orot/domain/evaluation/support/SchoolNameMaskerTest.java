package com.slop.orot.domain.evaluation.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SchoolNameMaskerTest {

    @Test
    @DisplayName("학교 이름 모양은 [가림]으로 바꾸고 나머지 문장은 그대로 둔다")
    void maskSchoolNames() {
        assertThat(SchoolNameMasker.mask("저는 한빛대학교 컴퓨터공학과를 졸업했고 인덱스를 추가했습니다."))
                .isEqualTo("저는 [가림] 컴퓨터공학과를 졸업했고 인덱스를 추가했습니다.");
        assertThat(SchoolNameMasker.mask("서울 과학 고등학교와 KAIST 대학원 경험"))
                .isEqualTo("서울 [가림]와 [가림] 경험");
        assertThat(SchoolNameMasker.mask("I studied at Seoul National University."))
                .isEqualTo("I studied at [가림].");
    }

    @Test
    @DisplayName("학교가 없는 문장과 빈 값은 바꾸지 않는다")
    void keepNormalText() {
        assertThat(SchoolNameMasker.mask("원인은 인덱스 누락이고 재발 방지책을 제시했다.")).isEqualTo("원인은 인덱스 누락이고 재발 방지책을 제시했다.");
        assertThat(SchoolNameMasker.mask(null)).isNull();
        assertThat(SchoolNameMasker.mask("")).isEmpty();
    }

    @Test
    @DisplayName("아주 긴 영어 문장에서도 정규식이 터지지 않는다")
    void longEnglishTextDoesNotOverflow() {
        String longText = "Ab ".repeat(20_000) + "Seoul National University";
        assertThat(SchoolNameMasker.mask(longText)).endsWith("[가림]");
    }
}
