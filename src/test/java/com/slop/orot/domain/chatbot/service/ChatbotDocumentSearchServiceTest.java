package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.chatbot.support.ChatbotGuideReader;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import com.slop.orot.infra.ai_external.ChatbotDocumentStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ChatbotDocumentSearchServiceTest {

    @Mock
    private ChatbotDocumentStore documentStore;
    @Mock
    private ChatbotProblemReader problemReader;
    @Mock private ChatbotGuideReader guideReader;
    @InjectMocks
    private ChatbotDocumentSearchService searchService;

    @Test
    @DisplayName("찾은 순서를 지키고, 문제는 DB에서 다시 읽은 글로 바꾸며, 모집이 끝난 문제는 뺀다")
    void replaceProblemsWithCurrentOnes() {
        ChatbotDocument guide = new ChatbotDocument(ChatbotDocumentType.GUIDE, "제출", null, "고칠 수 없어요.");
        ChatbotDocument current = problem(1L, "지금 내용");
        given(documentStore.searchProblems(eq("질문"), anyInt())).willReturn(
                Stream.of(problem(2L, "마감된 문제"), problem(1L, "예전 내용"), guide)
                        .map(ChatbotDocument::toStored).toList());
        given(problemReader.readOpen(List.of(2L, 1L))).willReturn(List.of(current));

        assertThat(searchService.search("질문", ChatPurpose.PROBLEM, 0)).containsExactly(current);
    }

    private static ChatbotDocument problem(Long problemId, String content) {
        return new ChatbotDocument(ChatbotDocumentType.PROBLEM, "문제 " + problemId, problemId, content);
    }

    @Test
    void fieldSelectionReadsMatchingOpenProblemsWithoutSemanticSearch() {
        ChatbotDocument current = problem(1L, "분야: 프론트엔드");
        given(problemReader.readOpenByField("프론트엔드", 0)).willReturn(List.of(current));
        assertThat(searchService.search("프론트엔드", ChatPurpose.PROBLEM, 0)).containsExactly(current);
        verifyNoInteractions(documentStore);
    }

    @Test
    @DisplayName("이미 소개한 문제 수만큼 더 찾는다")
    void readsMoreAsProblemsAreIntroduced() {
        ChatbotDocument next = problem(4L, "분야: 프론트엔드");
        given(problemReader.readOpenByField("프론트엔드", 3)).willReturn(List.of(next));
        given(documentStore.searchProblems("React 성능 문제", 11)).willReturn(List.of());

        assertThat(searchService.search("프론트엔드", ChatPurpose.PROBLEM, 3)).containsExactly(next);
        assertThat(searchService.search("React 성능 문제", ChatPurpose.PROBLEM, 3)).isEmpty();
    }

    @Test
    void emptyFieldDoesNotFallBackToOtherFields() {
        given(problemReader.readOpenByField("보안", 0)).willReturn(List.of());
        assertThat(searchService.search("보안", ChatPurpose.PROBLEM, 0)).isEmpty();
        verifyNoInteractions(documentStore);
    }

    @Test
    void explicitExplanationUsesFieldDocuments() {
        ChatbotDocument field = new ChatbotDocument(ChatbotDocumentType.FIELD, "프론트엔드", null, "화면을 만드는 분야");
        given(guideReader.readAll()).willReturn(List.of(field));
        assertThat(searchService.search("프론트엔드가 어떤 분야예요?", ChatPurpose.FIELD, 0)).containsExactly(field);
        verifyNoInteractions(documentStore);
    }

    @Test
    void guideAndFieldPurposesNeverReceiveProblemDocuments() {
        var guide = new ChatbotDocument(ChatbotDocumentType.GUIDE, "제출", null, "안내");
        var field = new ChatbotDocument(ChatbotDocumentType.FIELD, "프론트엔드", null, "설명");
        given(guideReader.readAll()).willReturn(List.of(guide, field));
        assertThat(searchService.search("제출", ChatPurpose.GUIDE, 0)).containsExactly(guide);
        assertThat(searchService.search("프론트엔드", ChatPurpose.FIELD, 0)).containsExactly(field);
        verifyNoInteractions(documentStore, problemReader);
    }

    @Test
    void comfortUsesNoDocuments() {
        assertThat(searchService.search("또 떨어졌어요", ChatPurpose.COMFORT, 0)).isEmpty();
        verifyNoInteractions(documentStore, problemReader, guideReader);
    }

    @Test
    void problemPurposeUsesProblemOnlyVectorSearch() {
        given(documentStore.searchProblems(eq("React 성능 문제"), anyInt())).willReturn(List.of());
        assertThat(searchService.search("React 성능 문제", ChatPurpose.PROBLEM, 0)).isEmpty();
        verifyNoInteractions(guideReader);
    }
}
