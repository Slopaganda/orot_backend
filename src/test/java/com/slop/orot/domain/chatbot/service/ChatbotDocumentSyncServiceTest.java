package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.chatbot.support.ChatbotGuideReader;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai_external.ChatbotDocumentStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatbotDocumentSyncServiceTest {

    private static final ChatbotDocument GUIDE =
            new ChatbotDocument(ChatbotDocumentType.GUIDE, "제출", null, "고칠 수 없어요.");
    private static final ChatbotDocument OPEN = problem(1L, "모집 중");
    private static final ChatbotDocument CLOSED = problem(2L, "마감");

    @Mock
    private ChatbotGuideReader guideReader;
    @Mock
    private ChatbotProblemReader problemReader;
    @Mock
    private ChatbotDocumentStore documentStore;
    @InjectMocks
    private ChatbotDocumentSyncService syncService;

    @BeforeEach
    void setUp() {
        given(guideReader.readAll()).willReturn(List.of(GUIDE));
        given(problemReader.readAllOpen()).willReturn(List.of(OPEN));
    }

    @Test
    @DisplayName("바뀐 것이 없으면 저장도 삭제도 하지 않는다")
    void nothingChanged() {
        given(documentStore.findHashes()).willReturn(Map.of(GUIDE.id(), GUIDE.hash(), OPEN.id(), OPEN.hash()));

        syncService.sync();

        verify(documentStore, never()).save(any());
        verify(documentStore, never()).delete(any());
    }

    @Test
    @DisplayName("내용이 바뀐 글만 저장한다")
    void saveChangedOnly() {
        given(documentStore.findHashes()).willReturn(Map.of(GUIDE.id(), "예전 값", OPEN.id(), OPEN.hash()));

        syncService.sync();

        verify(documentStore).save(argThat(documents -> documents.size() == 1
                && documents.getFirst().getId().equals(GUIDE.id().toString())));
    }

    @Test
    @DisplayName("OpenAI 오류로 저장이 실패해도 마감된 문제는 먼저 지운다")
    void deleteBeforeSave() {
        given(documentStore.findHashes()).willReturn(Map.of(CLOSED.id(), CLOSED.hash()));
        willThrow(new LlmException("OpenAI 오류")).given(documentStore).save(any());

        assertThatThrownBy(() -> syncService.sync()).isInstanceOf(LlmException.class);

        verify(documentStore).delete(Set.of(CLOSED.id()));
    }

    @Test
    @DisplayName("저장한 모양에서 같은 글을 되살린다")
    void storedRoundTrip() {
        given(documentStore.findHashes()).willReturn(Map.of());

        syncService.sync();

        verify(documentStore).save(argThat(documents -> documents.stream()
                .map(ChatbotDocument::fromStored).toList().equals(List.of(GUIDE, OPEN))));
    }

    private static ChatbotDocument problem(Long problemId, String title) {
        return new ChatbotDocument(ChatbotDocumentType.PROBLEM, title, problemId, title + " 내용");
    }
}
