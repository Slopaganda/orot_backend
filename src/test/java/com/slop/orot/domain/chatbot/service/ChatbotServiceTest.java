package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.dto.ChatAnswerResponse;
import com.slop.orot.domain.chatbot.dto.ChatMessageResponse;
import com.slop.orot.domain.chatbot.dto.ChatMessageSendRequest;
import com.slop.orot.domain.chatbot.entity.ChatMessage;
import com.slop.orot.domain.chatbot.entity.ChatRole;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import com.slop.orot.domain.chatbot.entity.ChatSession;
import com.slop.orot.domain.chatbot.support.ChatSource;
import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.chatbot.support.ChatbotPromptBuilder;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai_external.ChatbotAiClient;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long SESSION_ID = 10L;
    private static final ChatbotDocument GUIDE =
            new ChatbotDocument(ChatbotDocumentType.GUIDE, "제출과 취소", null, "고칠 수 없어요.");
    private static final ChatbotDocument PROBLEM =
            new ChatbotDocument(ChatbotDocumentType.PROBLEM, "주문 API 지연", 7L, "내용");

    @Mock
    private ChatHistoryService chatHistoryService;
    @Mock
    private ChatbotDocumentSearchService searchService;
    @Mock
    private ChatbotAiClient aiClient;
    @Mock
    private EntityManagerFactory entityManagerFactory;
    @Mock private ChatbotIntentService intentService;

    private ChatbotService chatbotService;

    @BeforeEach
    void setUp() {
        chatbotService = service(1);
        org.mockito.Mockito.lenient().when(chatHistoryService.getPurpose(any(), any())).thenReturn(ChatPurpose.PROBLEM);
        org.mockito.Mockito.lenient().when(intentService.resolve(any(), any(), anyString()))
                .thenReturn(new ChatbotAiClient.Route(ChatPurpose.PROBLEM, ChatbotAiClient.Decision.ANSWER));
    }

    @Test
    @DisplayName("AI가 고른 번호의 글만 근거로 돌려주고, 겹치거나 없는 번호는 버린다")
    void pickSources() {
        given(searchService.search("질문", ChatPurpose.PROBLEM, 0)).willReturn(List.of(GUIDE, PROBLEM));
        given(aiClient.answer(anyString(), any(), eq("질문")))
                .willReturn(new ChatbotAiClient.Result(" 답변 ", Arrays.asList(2, 2, null, 0, 3)));
        given(chatHistoryService.saveAnswer(MEMBER_ID, null, "질문", "답변", List.of(ChatSource.from(PROBLEM)), null, ChatPurpose.PROBLEM)).willReturn(savedAnswer());

        ChatAnswerResponse response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(null, " 질문 "));

        assertThat(response).isEqualTo(new ChatAnswerResponse(SESSION_ID, 20L, "답변",
                List.of(new ChatAnswerResponse.Source(ChatbotDocumentType.PROBLEM, "주문 API 지연", 7L)), ChatPurpose.PROBLEM));
    }

    @Test
    @DisplayName("이어지는 질문은 바로 앞 질문을 붙여 검색하고, 지난 대화를 AI에게 함께 보낸다")
    void followUpQuestion() {
        given(chatHistoryService.getRecentMessages(eq(MEMBER_ID), eq(SESSION_ID), anyInt())).willReturn(List.of(
                message(ChatRole.USER, "포인트가 뭐예요?"), message(ChatRole.ASSISTANT, "보상이에요.")));
        given(searchService.search("포인트가 뭐예요?\n어디에 써요?", ChatPurpose.PROBLEM, 0)).willReturn(List.of());
        given(aiClient.answer(anyString(), argThat(history -> history.size() == 2), eq("어디에 써요?")))
                .willReturn(new ChatbotAiClient.Result("마을에 써요.", null));
        given(chatHistoryService.saveAnswer(MEMBER_ID, SESSION_ID, "어디에 써요?", "마을에 써요.", List.of(), null, ChatPurpose.PROBLEM))
                .willReturn(savedAnswer());

        assertThat(chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "어디에 써요?")).sources())
                .isEmpty();
    }

    @Test
    @DisplayName("답변에 실패하면 저장하지 않고, 다음 질문은 다시 받을 수 있다")
    void failureSavesNothing() {
        given(searchService.search("질문", ChatPurpose.PROBLEM, 0)).willReturn(List.of());
        given(aiClient.answer(anyString(), any(), anyString())).willThrow(new LlmException("오류"));

        // 자리가 하나뿐이라, 반납하지 않으면 두 번째는 CHATBOT_BUSY가 된다
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(null, "질문")))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CHATBOT_ANSWER_FAILED);
        }
        verify(chatHistoryService, never()).saveAnswer(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("남의 대화방이면 AI를 부르지 않고 그대로 404로 알린다")
    void otherSession() {
        given(chatHistoryService.getRecentMessages(eq(MEMBER_ID), eq(SESSION_ID), anyInt()))
                .willThrow(new BusinessException(ErrorCode.CHAT_SESSION_NOT_FOUND));

        assertThatThrownBy(() -> chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "질문")))
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_SESSION_NOT_FOUND);
        verifyNoInteractions(searchService, aiClient);
    }

    @Test
    @DisplayName("자리가 없으면 기다리지 않고 바로 거절한다")
    void busy() {
        assertThatThrownBy(() -> service(0).answer(MEMBER_ID, new ChatMessageSendRequest(null, "질문")))
                .extracting("errorCode").isEqualTo(ErrorCode.CHATBOT_BUSY);
        verifyNoInteractions(chatHistoryService, searchService, aiClient);
    }

    private ChatbotService service(int maxConcurrent) {
        return new ChatbotService(chatHistoryService, searchService, new ChatbotPromptBuilder(), aiClient, intentService,
                entityManagerFactory, maxConcurrent);
    }

    @Test
    void requestsTitleOnlyWhenThirdAnswerIsDueAndSavesItWithSources() {
        given(chatHistoryService.needsTitleOnNextAnswer(MEMBER_ID, SESSION_ID)).willReturn(true);
        given(searchService.search("질문", ChatPurpose.PROBLEM, 0)).willReturn(List.of());
        given(aiClient.answer(argThat(prompt -> prompt.contains("대화 제목 생성")), any(), eq("질문")))
                .willReturn(new ChatbotAiClient.Result("답변", List.of(), "제출과 평가 안내"));
        given(chatHistoryService.saveAnswer(MEMBER_ID, SESSION_ID, "질문", "답변", List.of(), "제출과 평가 안내", ChatPurpose.PROBLEM))
                .willReturn(savedAnswer());
        chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "질문"));
        verify(chatHistoryService).saveAnswer(MEMBER_ID, SESSION_ID, "질문", "답변", List.of(), "제출과 평가 안내", ChatPurpose.PROBLEM);
    }

    private static ChatMessageResponse message(ChatRole role, String content) {
        return new ChatMessageResponse(1L, role, content, LocalDateTime.now());
    }

    @Test
    void newFieldSelectionOverridesPreviousFieldInSearchQuery() {
        given(chatHistoryService.getRecentMessages(eq(MEMBER_ID), eq(SESSION_ID), anyInt())).willReturn(List.of(
                message(ChatRole.USER, "백엔드"), message(ChatRole.ASSISTANT, "백엔드 문제를 추천해요")));
        given(searchService.search("프론트엔드", ChatPurpose.PROBLEM, 0)).willReturn(List.of());
        given(aiClient.answer(anyString(), any(), eq("프론트엔드")))
                .willReturn(new ChatbotAiClient.Result("지금 모집 중인 문제는 없어요.", List.of()));
        given(chatHistoryService.saveAnswer(MEMBER_ID, SESSION_ID, "프론트엔드", "지금 모집 중인 문제는 없어요.", List.of(), null, ChatPurpose.PROBLEM))
                .willReturn(savedAnswer());
        chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "프론트엔드"));
        verify(searchService).search("프론트엔드", ChatPurpose.PROBLEM, 0);
    }

    private static ChatMessage savedAnswer() {
        ChatSession session = ChatSession.builder().title("질문").build();
        ReflectionTestUtils.setField(session, "chatSessionId", SESSION_ID);
        ChatMessage message = ChatMessage.builder().chatSession(session).role(ChatRole.ASSISTANT).content("답변").build();
        ReflectionTestUtils.setField(message, "chatMessageId", 20L);
        return message;
    }

    @ParameterizedTest
    @EnumSource(value = ChatbotAiClient.Decision.class, names = {"OUT_OF_SCOPE", "SOLUTION_REQUEST", "INTERNAL_REQUEST"})
    void rejectsBeforeSearchAndDoesNotSaveOrChangePurpose(ChatbotAiClient.Decision decision) {
        given(intentService.resolve(eq(ChatPurpose.PROBLEM), any(), eq("아무 말")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.PROBLEM, decision));
        given(intentService.refusal(decision, ChatPurpose.PROBLEM)).willReturn("거절 안내");
        var response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "아무 말"));
        assertThat(response.content()).isEqualTo("거절 안내");
        assertThat(response.purpose()).isEqualTo(ChatPurpose.PROBLEM);
        assertThat(response.sources()).isEmpty();
        assertThat(response.messageId()).isNull();
        verifyNoInteractions(searchService, aiClient);
        verify(chatHistoryService, never()).saveAnswer(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void explicitPurposeSwitchUsesNewPurposePromptAndDocuments() {
        given(intentService.resolve(eq(ChatPurpose.PROBLEM), any(), eq("포인트는 어떻게 받아요?")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.GUIDE, ChatbotAiClient.Decision.ANSWER));
        given(searchService.search("포인트는 어떻게 받아요?", ChatPurpose.GUIDE, 0)).willReturn(List.of(GUIDE));
        given(aiClient.answer(argThat(prompt -> prompt.contains("서비스 소개·이용 안내(GUIDE)")), any(), anyString()))
                .willReturn(new ChatbotAiClient.Result("포인트 안내", List.of(1)));
        given(chatHistoryService.saveAnswer(MEMBER_ID, SESSION_ID, "포인트는 어떻게 받아요?", "포인트 안내",
                List.of(ChatSource.from(GUIDE)), null, ChatPurpose.GUIDE)).willReturn(savedAnswer());
        var response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "포인트는 어떻게 받아요?"));
        assertThat(response.purpose()).isEqualTo(ChatPurpose.GUIDE);
        assertThat(response.sources()).allSatisfy(source -> assertThat(source.type()).isEqualTo(ChatbotDocumentType.GUIDE));
    }

    @Test
    void clarificationIsSavedWithoutCountingAsNormalAnswer() {
        given(intentService.resolve(eq(ChatPurpose.PROBLEM), any(), eq("애매한 요청")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.PROBLEM, ChatbotAiClient.Decision.CLARIFY));
        given(intentService.clarification("애매한 요청", ChatPurpose.PROBLEM)).willReturn("어떤 도움이 필요하세요?");
        given(chatHistoryService.saveClarification(MEMBER_ID, SESSION_ID, "애매한 요청", "어떤 도움이 필요하세요?", ChatPurpose.PROBLEM))
                .willReturn(savedAnswer());
        chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "애매한 요청"));
        verifyNoInteractions(searchService, aiClient);
        verify(chatHistoryService, never()).saveAnswer(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void crisisUsesFixedGuidanceAndKeepsContextWithoutCallingAnswerAi() {
        given(intentService.resolve(eq(ChatPurpose.PROBLEM), any(), eq("위험한 말")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.COMFORT, ChatbotAiClient.Decision.CRISIS));
        given(intentService.crisis()).willReturn("상담 창구 안내");
        given(chatHistoryService.saveClarification(MEMBER_ID, SESSION_ID, "위험한 말", "상담 창구 안내", ChatPurpose.COMFORT))
                .willReturn(savedAnswer());
        var response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "위험한 말"));
        assertThat(response.content()).isEqualTo("상담 창구 안내");
        assertThat(response.purpose()).isEqualTo(ChatPurpose.COMFORT);
        verifyNoInteractions(searchService, aiClient);
        verify(chatHistoryService, never()).saveAnswer(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void switchingToProblemsCarriesFieldFromConversationInResolvedSearchQuery() {
        given(chatHistoryService.getPurpose(MEMBER_ID, SESSION_ID)).willReturn(ChatPurpose.FIELD);
        given(intentService.resolve(eq(ChatPurpose.FIELD), any(), eq("그 분야 문제 찾아 줘")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.PROBLEM, ChatbotAiClient.Decision.ANSWER, "프론트엔드"));
        given(searchService.search("프론트엔드", ChatPurpose.PROBLEM, 0)).willReturn(List.of(PROBLEM));
        given(aiClient.answer(anyString(), any(), eq("그 분야 문제 찾아 줘")))
                .willReturn(new ChatbotAiClient.Result("추천해요", List.of(1)));
        given(chatHistoryService.saveAnswer(MEMBER_ID, SESSION_ID, "그 분야 문제 찾아 줘", "추천해요",
                List.of(ChatSource.from(PROBLEM)), null, ChatPurpose.PROBLEM)).willReturn(savedAnswer());
        var response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "그 분야 문제 찾아 줘"));
        assertThat(response.purpose()).isEqualTo(ChatPurpose.PROBLEM);
        verify(searchService).search("프론트엔드", ChatPurpose.PROBLEM, 0);
    }

    @Test
    void thanksDoesNotTriggerAnotherSearchOrConditionQuestion() {
        given(intentService.resolve(eq(ChatPurpose.PROBLEM), any(), eq("고마워")))
                .willReturn(new ChatbotAiClient.Route(ChatPurpose.PROBLEM, ChatbotAiClient.Decision.ACKNOWLEDGE));
        given(intentService.acknowledge()).willReturn("언제든 이어서 도와드릴게요.");
        var response = chatbotService.answer(MEMBER_ID, new ChatMessageSendRequest(SESSION_ID, "고마워"));
        assertThat(response.content()).isEqualTo("언제든 이어서 도와드릴게요.");
        assertThat(response.purpose()).isEqualTo(ChatPurpose.PROBLEM);
        assertThat(response.messageId()).isNull();
        verifyNoInteractions(searchService, aiClient);
        verify(chatHistoryService, never()).saveAnswer(any(), any(), any(), any(), any(), any(), any());
    }
}
