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
        // 위험한 말 뒤에 "모르겠어"처럼 짧게 답해도 문제나 분야를 묻지 않고 마음 이야기로 이어 간다
        if (route.decision() == CRISIS) {
            return new ChatbotAiClient.Route(ChatPurpose.COMFORT, CRISIS);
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
                    case COMFORT -> "어떤 일로 마음이 힘든지 편하게 이야기해 주세요.";
                    case AUTO -> "어떤 걸 도와드릴까요? 이용 방법, 문제 찾기, 분야 상담을 도와드릴 수 있고, 지친 마음을 이야기하셔도 좋아요.";
                });
    }

    // 거절한 이유에 맞는 문구를 돌려준다. 위로 대화에서는 메뉴를 늘어놓지 않고 하던 이야기로 돌아오게 한다
    public String refusal(ChatbotAiClient.Decision decision, ChatPurpose purpose) {
        return switch (decision) {
            case SOLUTION_REQUEST -> "제출용 답안이나 코드를 대신 작성해 드릴 수는 없어요. 문제 참여 방법이나 제출 절차는 안내해 드릴게요.";
            case INTERNAL_REQUEST -> "평가 기준이나 내부 설정은 알려 드릴 수 없어요. 평가 절차나 결과 보는 방법은 안내해 드릴게요.";
            default -> purpose == ChatPurpose.COMFORT
                    ? "그 이야기는 제가 도와드리기 어려워요. 지치거나 속상한 마음이라면 편하게 더 들려주세요."
                    : "그 내용은 제가 안내하는 범위에 없어요. 오롯 이용 방법, 풀 만한 문제 찾기, 분야 상담은 도와드릴 수 있어요.";
        };
    }

    // 전화번호가 틀리지 않도록 AI에게 맡기지 않고 여기에 적어 둔다
    public String crisis() {
        return "많이 힘드셨겠어요. 지금은 혼자 버티지 말고 바로 이야기할 수 있는 사람과 연결되면 좋겠어요. "
                + "자살예방상담전화 109는 24시간 상담해 주고, 전화가 어려우면 109로 문자를 보내도 돼요. "
                + "지금 당장 위험하다면 119나 112에 연락해 주세요.";
    }

    public String acknowledge() {
        return "네, 필요하면 언제든 이어서 도와드릴게요.";
    }
}
