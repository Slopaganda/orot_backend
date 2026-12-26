package com.slop.orot.domain.chatbot.controller;

import com.slop.orot.domain.chatbot.dto.ChatAnswerResponse;
import com.slop.orot.domain.chatbot.dto.ChatConsultSaveRequest;
import com.slop.orot.domain.chatbot.dto.ChatConsultSaveResponse;
import com.slop.orot.domain.chatbot.dto.ChatSessionRenameRequest;
import com.slop.orot.domain.chatbot.dto.ChatMessageResponse;
import com.slop.orot.domain.chatbot.dto.ChatMessageSendRequest;
import com.slop.orot.domain.chatbot.dto.ChatSessionResponse;
import com.slop.orot.domain.chatbot.service.ChatHistoryService;
import com.slop.orot.domain.chatbot.service.ChatbotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;
    private final ChatHistoryService chatHistoryService;

    /**
     * 챗봇에게 질문하기 API
     * 답변이 완성되면 한 번에 내려준다. 답변에 실패하면 질문도 새 대화방도 저장하지 않는다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  대화방 ID(없으면 새 대화)와 질문
     * @return 201, 대화방 ID와 답변, 근거
     */
    @PostMapping("/messages")
    public ResponseEntity<ChatAnswerResponse> send(@AuthenticationPrincipal Long memberId,
                                                   @Valid @RequestBody ChatMessageSendRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatbotService.answer(memberId, request));
    }

    /**
     * 분야 상담 저장 API
     * 질문 3개에 모두 답했을 때 한 번 부른다. AI를 부르지 않는다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  대화방 ID(없으면 새 대화)와 답 3개
     * @return 201, 저장한 대화방 ID
     */
    @PostMapping("/consults")
    public ResponseEntity<ChatConsultSaveResponse> saveConsult(@AuthenticationPrincipal Long memberId,
                                                               @Valid @RequestBody ChatConsultSaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatHistoryService.saveConsult(memberId, request));
    }

    /**
     * 지난 대화 목록 조회 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 200, 내 대화방. 최신순으로 50개까지
     */
    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSessionResponse>> getSessions(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(chatHistoryService.getSessions(memberId));
    }

    @PatchMapping("/sessions/{sessionId}")
    public ResponseEntity<ChatSessionResponse> rename(@AuthenticationPrincipal Long memberId,
            @PathVariable Long sessionId, @Valid @RequestBody ChatSessionRenameRequest request) {
        return ResponseEntity.ok(chatHistoryService.rename(memberId, sessionId, request.title()));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Long memberId, @PathVariable Long sessionId) {
        chatHistoryService.delete(memberId, sessionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 지난 대화 메시지 조회 API
     * 남의 대화방은 없는 대화방과 같은 404다.
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param sessionId 대화방 ID
     * @return 200, 오래된 순서의 메시지. 최근 200개까지
     */
    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<List<ChatMessageResponse>> getMessages(@AuthenticationPrincipal Long memberId,
                                                                 @PathVariable Long sessionId) {
        return ResponseEntity.ok(chatHistoryService.getMessages(memberId, sessionId));
    }
}
