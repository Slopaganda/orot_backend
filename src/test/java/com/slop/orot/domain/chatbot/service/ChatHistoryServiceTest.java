package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.dto.ChatConsultSaveRequest;
import com.slop.orot.domain.chatbot.dto.ChatMessageResponse;
import com.slop.orot.domain.chatbot.entity.ChatMessage;
import com.slop.orot.domain.chatbot.entity.ChatRole;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import com.slop.orot.domain.chatbot.entity.ChatSession;
import com.slop.orot.domain.chatbot.repository.ChatMessageRepository;
import com.slop.orot.domain.chatbot.repository.ChatSessionRepository;
import com.slop.orot.domain.chatbot.support.ChatSource;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class ChatHistoryServiceTest {
    @Mock ChatSessionRepository sessions;
    @Mock ChatMessageRepository messages;
    @Mock UserRepository users;
    ChatHistoryService service;
    ChatSession session;

    @BeforeEach
    void setUp() {
        service = new ChatHistoryService(sessions, messages, users);
        User user = org.mockito.Mockito.mock(User.class);
        given(user.getUserId()).willReturn(2L);
        given(users.findByMember_MemberId(1L)).willReturn(Optional.of(user));
        session = ChatSession.builder().title("첫 질문").build();
        ReflectionTestUtils.setField(session, "chatSessionId", 10L);
    }

    @Test
    void savesSourcesWithAnswerAndRestoresSnapshot() {
        given(sessions.findOwnForUpdate(10L, 2L)).willReturn(Optional.of(session));
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        List<ChatSource> sources = List.of(new ChatSource(ChatbotDocumentType.PROBLEM, "주문 API 개선", 7L));
        ChatMessage saved = service.saveAnswer(1L, 10L, "추천해 줘", "이 문제를 추천해요", sources, null, ChatPurpose.PROBLEM);
        assertThat(ChatMessageResponse.from(saved).sources()).isEqualTo(sources);
        assertThat(session.getAnswerCount()).isEqualTo(1);
    }

    @Test
    void consultDoesNotCountAsNormalAnswers() {
        given(sessions.findOwnForUpdate(10L, 2L)).willReturn(Optional.of(session));
        service.saveConsult(1L, new ChatConsultSaveRequest(10L, List.of(
                new ChatConsultSaveRequest.Answer("서버", "백엔드"),
                new ChatConsultSaveRequest.Answer("운영", "DevOps"),
                new ChatConsultSaveRequest.Answer("서버", "백엔드"))));
        assertThat(session.getAnswerCount()).isZero();
        assertThat(session.needsTitleOnNextAnswer()).isFalse();
    }

    @Test
    void cannotRenameOrDeleteOthersSession() {
        given(sessions.findOwnForUpdate(10L, 2L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.rename(1L, 10L, "새 제목"))
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_SESSION_NOT_FOUND);
        assertThatThrownBy(() -> service.delete(1L, 10L))
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_SESSION_NOT_FOUND);
        verify(sessions, never()).delete(any());
    }

    @Test
    void renameIsMarkedManualAndDeleteUsesOwnedSession() {
        given(sessions.findOwnForUpdate(10L, 2L)).willReturn(Optional.of(session));
        assertThat(service.rename(1L, 10L, "직접 정한 제목").title()).isEqualTo("직접 정한 제목");
        service.delete(1L, 10L);
        verify(sessions).delete(session);
    }

    @Test
    void clarificationKeepsContextWithoutAdvancingTitleCounter() {
        given(sessions.findOwnForUpdate(10L, 2L)).willReturn(Optional.of(session));
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        service.saveClarification(1L, 10L, "프론트엔드", "설명과 문제 찾기 중 무엇을 원하세요?", ChatPurpose.AUTO);
        assertThat(session.getAnswerCount()).isZero();
        assertThat(session.getPurpose()).isEqualTo(ChatPurpose.AUTO);
    }
}
