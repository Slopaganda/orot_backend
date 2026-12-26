package com.slop.orot.domain.chatbot.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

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

    @Test
    void generatesTitleOnlyAfterThreeSuccessfulAnswers() {
        ChatSession session = ChatSession.builder().title("첫 질문").build();
        session.recordAnswer("이른 제목");
        assertThat(session.getTitle()).isEqualTo("첫 질문");
        assertThat(session.needsTitleOnNextAnswer()).isFalse();
        session.recordAnswer(null);
        assertThat(session.needsTitleOnNextAnswer()).isTrue();
        session.recordAnswer("제출과 평가 안내");
        assertThat(session.getTitleStatus()).isEqualTo(ChatTitleStatus.AUTO);
        assertThat(session.getTitle()).isEqualTo("제출과 평가 안내");
        session.recordAnswer("다른 제목");
        assertThat(session.getTitle()).isEqualTo("제출과 평가 안내");
        assertThat(session.needsTitleOnNextAnswer()).isFalse();
    }

    @Test
    void manualRenameWinsOverLateGeneratedTitle() {
        ChatSession session = ChatSession.builder().title("첫 질문").build();
        session.recordAnswer(null);
        session.recordAnswer(null);
        session.rename("  내가\n 정한 제목  ");
        session.recordAnswer("늦게 도착한 자동 제목");
        assertThat(session.getTitle()).isEqualTo("내가 정한 제목");
        assertThat(session.getTitleStatus()).isEqualTo(ChatTitleStatus.MANUAL);
        assertThat(session.needsTitleOnNextAnswer()).isFalse();
    }

    @Test
    void missingTitleKeepsConversationAndCanRetryOnNextAnswer() {
        ChatSession session = ChatSession.builder().title("첫 질문").build();
        session.recordAnswer(null);
        session.recordAnswer(null);
        session.recordAnswer(" ");
        assertThat(session.getAnswerCount()).isEqualTo(3);
        assertThat(session.getTitle()).isEqualTo("첫 질문");
        assertThat(session.needsTitleOnNextAnswer()).isTrue();
        session.recordAnswer("정상 제목");
        assertThat(session.getTitleStatus()).isEqualTo(ChatTitleStatus.AUTO);
    }

    private static String title(String question) {
        return ChatSession.builder().title(question).build().getTitle();
    }
}
