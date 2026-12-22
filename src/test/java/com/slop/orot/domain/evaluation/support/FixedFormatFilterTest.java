package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingVerdict;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredEvidence;
import com.slop.orot.domain.evaluation.dto.RequiredVerdict;
import com.slop.orot.domain.submission.support.PrivacyChecker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FixedFormatFilterTest {

    private final FixedFormatFilter filter = new FixedFormatFilter(new PrivacyChecker(), 30);

    private static final String NORMAL = "커넥션 풀이 고갈되어 응답이 지연되었습니다. 슬로우 쿼리 로그에서 인덱스 누락을 확인했습니다.";

    @Test
    @DisplayName("빈 답안, 짧은 답안, 글자 반복, 낱자만, 숫자·기호만이면 거른다")
    void meaningless() {
        assertThat(filter.isMeaningless(null)).isTrue();
        assertThat(filter.isMeaningless("   \n ")).isTrue();
        assertThat(filter.isMeaningless("인덱스를 추가하면 됩니다.")).isTrue();
        assertThat(filter.isMeaningless("ㅋ".repeat(100))).isTrue();
        assertThat(filter.isMeaningless("ㅋㅋ ㅠㅠ ㅎㅎ ".repeat(20))).isTrue();
        assertThat(filter.isMeaningless("a".repeat(50) + " 모르겠어요")).isTrue();
        assertThat(filter.isMeaningless("1234567890 !@#$%^&*() 1234567890 =+-")).isTrue();
    }

    @Test
    @DisplayName("구분선이나 웃음이 섞여 있어도 내용이 충분하면 통과")
    void meaningful() {
        assertThat(filter.isMeaningless(NORMAL)).isFalse();
        assertThat(filter.isMeaningless("## 원인\n----------\n" + NORMAL + " ㅎㅎ")).isFalse();
        assertThat(filter.isMeaningless("コネクションプールが枯渇して応答が遅れました。スロークエリログでインデックス漏れを確認しました。")).isFalse();
        assertThat(filter.isMeaningless("Пул соединений исчерпан, поэтому ответы задерживались; добавим индекс.")).isFalse();
        assertThat(filter.isMeaningless("timeout을 1.5초로 줄이고 retry는 3회로 제한해 연쇄 장애를 막습니다.")).isFalse();
    }

    @Test
    @DisplayName("기업용 요약과 판정 인용·이유의 이메일, 휴대폰 번호, URL을 가리고 참여자 피드백은 그대로 둔다")
    void maskForCompany() {
        String pii = "연락은 abc.def@example.com 또는 010-1234-5678, 포트폴리오 https://github.com/me 참고";
        LlmEvaluationResult result = new LlmEvaluationResult(
                new RequiredVerdict(true, List.of(new RequiredEvidence("조건 " + pii, pii),
                        new RequiredEvidence("재발 방지", "알림을 추가한다")), "근거 " + pii),
                new DisqualifyingVerdict(false, "", "www.blog.com 언급"),
                "요약 " + pii, pii);

        LlmEvaluationResult masked = filter.maskForCompany(result);

        String expected = "연락은 [가림] 또는 [가림], 포트폴리오 [가림] 참고";
        assertThat(masked.companySummary()).isEqualTo("요약 " + expected);
        assertThat(masked.required().evidences()).containsExactly(
                new RequiredEvidence("조건 " + expected, expected),
                new RequiredEvidence("재발 방지", "알림을 추가한다"));
        assertThat(masked.required().reason()).isEqualTo("근거 " + expected);
        assertThat(masked.disqualifying().reason()).isEqualTo("[가림] 언급");
        assertThat(masked.disqualifying().quote()).isEmpty();
        assertThat(masked.participantFeedback()).isEqualTo(pii);
    }

    @Test
    @DisplayName("이메일·휴대폰 번호·URL이 겹치면 한 번만 가리고 주변 문장은 보존한다")
    void maskOverlapping() {
        assertThat(filter.mask("번호 01012345678@mail.com 입니다"))
                .isEqualTo("번호 [가림] 입니다");
        assertThat(filter.mask("주소 https://site.com/u/me@mail.com 와 010-1111-2222 참고"))
                .isEqualTo("주소 [가림] 와 [가림] 참고");
    }
}
