package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.dto.ChatConsultSaveRequest;
import com.slop.orot.domain.chatbot.dto.ChatConsultSaveResponse;
import com.slop.orot.domain.chatbot.dto.ChatMessageResponse;
import com.slop.orot.domain.chatbot.dto.ChatSessionResponse;
import com.slop.orot.domain.chatbot.entity.ChatMessage;
import com.slop.orot.domain.chatbot.entity.ChatRole;
import com.slop.orot.domain.chatbot.entity.ChatSession;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import com.slop.orot.domain.chatbot.repository.ChatMessageRepository;
import com.slop.orot.domain.chatbot.repository.ChatSessionRepository;
import com.slop.orot.domain.chatbot.support.ConsultScript;
import com.slop.orot.domain.chatbot.support.ChatSource;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 챗봇 대화를 읽고 저장한다. 본인의 대화방만 다룬다.
 */
@Service
@RequiredArgsConstructor
public class ChatHistoryService {

    private static final Limit MAX_SESSIONS = Limit.of(50);
    private static final Limit MAX_MESSAGES = Limit.of(200);

    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ChatSessionResponse> getSessions(Long memberId) {
        return chatSessionRepository
                .findByUser_UserIdOrderByChatSessionIdDesc(findUser(memberId).getUserId(), MAX_SESSIONS).stream()
                .map(ChatSessionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getMessages(Long memberId, Long sessionId) {
        return readLatest(findOwnSession(findUser(memberId), sessionId), MAX_MESSAGES);
    }

    /**
     * 답변할 때 참고할 최근 메시지를 읽는다.
     *
     * @param memberId  로그인한 회원 ID
     * @param sessionId 대화방 ID. 새 대화면 null
     * @param limit     읽을 최대 개수
     * @return 오래된 순서의 메시지. 새 대화면 빈 목록
     * @throws BusinessException 참여자가 아니면 ACCESS_DENIED, 내 대화방이 아니면 CHAT_SESSION_NOT_FOUND
     */
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getRecentMessages(Long memberId, Long sessionId, int limit) {
        User user = findUser(memberId);
        return sessionId == null ? List.of() : readLatest(findOwnSession(user, sessionId), Limit.of(limit));
    }

    /**
     * 질문과 답변을 함께 저장한다. 대화방 ID가 없으면 대화방부터 만든다.
     *
     * @param memberId  로그인한 회원 ID
     * @param sessionId 대화방 ID. 새 대화면 null
     * @param question  질문
     * @param answer    답변
     * @return 저장한 답변 메시지
     */
    @Transactional
    public ChatMessage saveAnswer(Long memberId, Long sessionId, String question, String answer,
                                  List<ChatSource> sources, String generatedTitle, ChatPurpose purpose) {
        ChatSession session = openSession(memberId, sessionId, question);
        chatMessageRepository.save(message(session, ChatRole.USER, question));
        session.recordAnswer(generatedTitle);
        session.changePurpose(purpose);
        return chatMessageRepository.save(ChatMessage.builder().chatSession(session).role(ChatRole.ASSISTANT)
                .content(answer).sources(sources).build());
    }

    @Transactional(readOnly = true)
    public ChatPurpose getPurpose(Long memberId, Long sessionId) {
        return sessionId == null ? ChatPurpose.AUTO : findOwnSession(findUser(memberId), sessionId).getPurpose();
    }

    @Transactional
    public ChatMessage saveClarification(Long memberId, Long sessionId, String question, String answer, ChatPurpose purpose) {
        ChatSession session = openSession(memberId, sessionId, question);
        session.changePurpose(purpose);
        chatMessageRepository.save(message(session, ChatRole.USER, question));
        return chatMessageRepository.save(message(session, ChatRole.ASSISTANT, answer));
    }

    @Transactional(readOnly = true)
    public boolean needsTitleOnNextAnswer(Long memberId, Long sessionId) {
        return sessionId != null && findOwnSession(findUser(memberId), sessionId).needsTitleOnNextAnswer();
    }

    @Transactional
    public ChatSessionResponse rename(Long memberId, Long sessionId, String title) {
        ChatSession session = openSession(memberId, sessionId, title);
        session.rename(title);
        return ChatSessionResponse.from(session);
    }

    @Transactional
    public void delete(Long memberId, Long sessionId) {
        ChatSession session = openSession(memberId, sessionId, "");
        chatSessionRepository.delete(session);
    }

    /**
     * 끝까지 마친 분야 상담을 저장한다. 챗봇이 한 말은 요청에서 받지 않고 서버가 만든다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  대화방 ID(없으면 새 대화)와 답 3개
     * @return 저장한 대화방
     * @throws BusinessException 참여자가 아니면 ACCESS_DENIED, 내 대화방이 아니면 CHAT_SESSION_NOT_FOUND
     */
    @Transactional
    public ChatConsultSaveResponse saveConsult(Long memberId, ChatConsultSaveRequest request) {
        List<ChatConsultSaveRequest.Answer> answers = request.answers();
        ConsultScript.Result result =
                ConsultScript.recommend(answers.stream().map(ChatConsultSaveRequest.Answer::field).toList());
        ChatSession session = openSession(memberId, request.sessionId(), "분야 상담: " + result.field());
        session.changePurpose(ChatPurpose.FIELD);

        // 질문과 답변이 번갈아 나오게 상담을 시작하는 말부터 저장한다
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(message(session, ChatRole.USER, ConsultScript.START));
        for (int i = 0; i < answers.size(); i++) {
            messages.add(message(session, ChatRole.ASSISTANT, ConsultScript.QUESTIONS.get(i)));
            messages.add(message(session, ChatRole.USER, answers.get(i).content().strip()));
        }
        messages.add(message(session, ChatRole.ASSISTANT, result.message()));
        chatMessageRepository.saveAll(messages);
        return new ChatConsultSaveResponse(session.getChatSessionId());
    }

    // 저장할 대화방을 연다. ID가 없으면 새로 만들고, 있으면 다른 저장과 섞이지 않게 잠근다
    private ChatSession openSession(Long memberId, Long sessionId, String title) {
        User user = findUser(memberId);
        return sessionId == null
                ? chatSessionRepository.save(ChatSession.builder().user(user).title(title).build())
                : chatSessionRepository.findOwnForUpdate(sessionId, user.getUserId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_SESSION_NOT_FOUND));
    }

    // 최근 것부터 정해진 개수만 읽고, 대화 순서로 뒤집는다
    private List<ChatMessageResponse> readLatest(ChatSession session, Limit limit) {
        return chatMessageRepository
                .findByChatSession_ChatSessionIdOrderByChatMessageIdDesc(session.getChatSessionId(), limit)
                .reversed().stream()
                .map(ChatMessageResponse::from)
                .toList();
    }

    // 기업·관리자 계정은 tbl_user 행이 없어 여기서도 걸러진다
    private User findUser(Long memberId) {
        return userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }

    // 남의 대화방은 403이 아니라 404로 응답해, 대화방 ID가 있는지도 숨긴다
    private ChatSession findOwnSession(User user, Long sessionId) {
        return chatSessionRepository.findByChatSessionIdAndUser_UserId(sessionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_SESSION_NOT_FOUND));
    }

    private static ChatMessage message(ChatSession session, ChatRole role, String content) {
        return ChatMessage.builder().chatSession(session).role(role).content(content).build();
    }
}
