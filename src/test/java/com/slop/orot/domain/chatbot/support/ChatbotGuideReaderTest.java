package com.slop.orot.domain.chatbot.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChatbotGuideReaderTest {

    @Test
    @DisplayName("제목마다 글 하나로 나누고 첫 제목 앞의 설명은 버린다")
    void parseByHeading() {
        List<ChatbotDocument> documents = ChatbotGuideReader.parse(ChatbotDocumentType.GUIDE,
                "# 파일 설명\n\n## 제출\n고칠 수 없어요.\n\n## 포인트\n10점\n20점\n");

        assertThat(documents).extracting(ChatbotDocument::title).containsExactly("제출", "포인트");
        assertThat(documents).extracting(ChatbotDocument::content)
                .containsExactly("제출\n고칠 수 없어요.", "포인트\n10점\n20점");
    }

    @Test
    @DisplayName("저장소의 글은 번호가 겹치지 않고, 분야 소개는 6개 분야를 모두 다룬다")
    void readBundledFiles() {
        List<ChatbotDocument> documents = new ChatbotGuideReader().readAll();

        assertThat(documents).extracting(ChatbotDocument::id).doesNotHaveDuplicates();
        assertThat(documents).filteredOn(document -> document.type() == ChatbotDocumentType.FIELD)
                .extracting(ChatbotDocument::title)
                .containsExactlyInAnyOrder("백엔드", "프론트엔드", "데이터", "AI", "DevOps", "보안");
        assertThat(documents).anyMatch(document -> document.type() == ChatbotDocumentType.GUIDE);
    }
}
