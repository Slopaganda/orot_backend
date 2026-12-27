package com.slop.orot.domain.chatbot.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConsultScriptTest {

    @Test
    void recognizesOnlyStandaloneFieldSelections() {
        for (String field : List.of("백엔드", "프론트엔드", "데이터", "AI", "DevOps", "보안")) {
            assertThat(ConsultScript.selectedField(" " + field + " ")).contains(field);
        }
        assertThat(ConsultScript.selectedField("devops")).contains("DevOps");
        assertThat(ConsultScript.selectedField("프론트엔드가 어떤 분야인지 설명해 주세요")).isEmpty();
        assertThat(ConsultScript.selectedField("포인트를 알려 주세요")).isEmpty();
    }

    @ParameterizedTest
    @DisplayName("많이 고른 분야를 먼저, 수가 같으면 나중에 고른 분야를 먼저 추천한다")
    @CsvSource({
            "백엔드, 백엔드, 보안, 백엔드, 보안",
            "보안, 백엔드, 백엔드, 백엔드, 보안",
            "백엔드, 데이터, AI, AI, 데이터",
            "데이터, 데이터, 데이터, 데이터, AI"
    })
    void recommend(String first, String second, String third, String field, String next) {
        ConsultScript.Result result = ConsultScript.recommend(List.of(first, second, third));

        assertThat(result.field()).isEqualTo(field);
        assertThat(result.message()).contains("**" + field + "**에 도착했어요", "**" + next + "**도 살펴볼 만해요");
    }

    @Test
    @DisplayName("결과에 고른 답의 수와 분야 설명을 담는다")
    void message() {
        assertThat(ConsultScript.recommend(List.of("프론트엔드", "백엔드", "프론트엔드")).message()).isEqualTo("""
                고르신 답을 따라 헤엄쳐 보니 **프론트엔드**에 도착했어요.

                답 3개 가운데 2개가 프론트엔드에 가까웠어요. 사용자가 직접 보고 누르는 화면을 만드는 분야예요.

                **백엔드**도 살펴볼 만해요. 화면 뒤에서 요청을 처리하고 데이터를 지키는 분야예요.""");
    }
}
