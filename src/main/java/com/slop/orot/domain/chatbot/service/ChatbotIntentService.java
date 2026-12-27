package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.dto.ChatMessageResponse;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import com.slop.orot.domain.chatbot.entity.ChatRole;
import com.slop.orot.domain.chatbot.support.ChatbotPromptBuilder;
import com.slop.orot.domain.chatbot.support.ConsultScript;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai_external.ChatbotAiClient;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.slop.orot.infra.ai_external.ChatbotAiClient.Decision.*;

@Service
@RequiredArgsConstructor
public class ChatbotIntentService {
    private final ChatbotAiClient aiClient;
    private final ChatbotPromptBuilder promptBuilder;

    public ChatbotAiClient.Route resolve(ChatPurpose current, List<ChatMessageResponse> history, String question) {
        // 정해진 분야 선택에는 의도 판정 AI를 다시 호출하지 않는다.
        if (ConsultScript.selectedField(question).isPresent()) {
            return new ChatbotAiClient.Route(current,
                    current == ChatPurpose.PROBLEM || current == ChatPurpose.FIELD ? ANSWER : CLARIFY, question);
        }
        var messages = history.stream().<Message>map(message -> message.role() == ChatRole.USER
                ? new UserMessage(message.content()) : new AssistantMessage(message.content())).toList();
        var route = aiClient.route(promptBuilder.routingPrompt(current), messages, question);
        if (route == null || route.decision() == null || route.purpose() == null) {
            throw new LlmException("챗봇 요청 목적을 판정하지 못했습니다.");
        }
        if (route.decision() != ANSWER) {
            return new ChatbotAiClient.Route(current, route.decision());
        }
        return route.purpose() == ChatPurpose.AUTO ? new ChatbotAiClient.Route(current, CLARIFY) : route;
    }

    public String clarification(String question, ChatPurpose purpose) {
        return ConsultScript.selectedField(question)
                .map(field -> field + " 분야에 대한 설명이 궁금한가요, 풀 만한 문제를 찾고 있나요?")
                .orElseGet(() -> switch (purpose) {
                    case PROBLEM -> "어떤 분야나 기술의 문제를 찾고 있나요? 관심 있는 분야나 해 보고 싶은 상황을 알려 주세요.";
                    case FIELD -> "어떤 일을 할 때 흥미를 느끼나요? 관심 있는 분야나 해 본 경험을 알려 주세요.";
                    case GUIDE -> "오롯의 어떤 이용 방법이 궁금한가요? 제출, 평가, 포인트처럼 궁금한 기능을 알려 주세요.";
                    case AUTO -> "오롯 이용 방법, 풀 만한 문제 찾기, 나에게 맞는 분야 상담 중 어떤 도움이 필요하세요?";
                });
    }

    public String outOfScope(ChatPurpose purpose) {
        return switch (purpose) {
            case PROBLEM -> "오롯에서 풀 만한 문제를 찾는 일을 도와드릴 수 있어요. 원하는 분야나 기술을 알려 주세요.";
            case GUIDE -> "오롯 서비스와 이용 방법을 안내해 드릴 수 있어요. 제출, 평가, 포인트 등 궁금한 이용 방법을 물어봐 주세요.";
            case FIELD -> "관심사와 경험을 바탕으로 분야를 알아보는 상담을 도와드릴 수 있어요. 해 보고 싶은 일이나 관심 분야를 알려 주세요.";
            case AUTO -> "오롯 이용 안내, 문제 찾기, 분야 상담을 도와드릴 수 있어요. 이 중 궁금한 내용을 알려 주세요.";
        };
    }

    public String acknowledge() {
        return "네, 필요하면 언제든 이어서 도와드릴게요.";
    }
}
