package com.slop.orot.domain.chatbot.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChatSessionTest {

    @Test
    @DisplayName("첫 질문을 한 줄로 만들어 제목으로 쓴다")
    void shortQuestion() {
        assertThat(title("  제출한 답을\n \u2028고칠 수 있나요? ")).isEqualTo("제출한 답을 고칠 수 있나요?");
    }

    @Test
    @DisplayName("긴 질문은 이모지가 깨지지 않게 50자로 줄인다")
    void longQuestion() {
        String title = title("🦆".repeat(60));

        assertThat(title).isEqualTo("🦆".repeat(49) + "…");
        assertThat(title.codePointCount(0, title.length())).isEqualTo(50);
    }

    private static String title(String question) {
        return ChatSession.builder().firstQuestion(question).build().getTitle();
    }
}
