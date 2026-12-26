package com.slop.orot.infra.ai_external;

import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 참여자 챗봇의 답변을 OpenAI에서 받는다.
 * GPT-6 모델은 추론을 켜면 temperature를 받지 않는다. 온도를 0으로 고정한 StructuredChatClient와 따로 둔다.
 */
@Component
public class ChatbotAiClient {

    // 추론에 쓰는 토큰도 이 한도에 들어간다
    private static final int MAX_COMPLETION_TOKENS = 3000;

    private final ChatClient chatClient;

    public ChatbotAiClient(@Value("${spring.ai.openai.api-key:}") String apiKey,
                           @Value("${spring.ai.openai.base-url:https://api.openai.com/v1}") String baseUrl,
                           @Value("${chatbot.answer.model}") String model,
                           @Value("${chatbot.answer.reasoning-effort}") String reasoningEffort,
                           @Value("${chatbot.answer.timeout-seconds}") long timeoutSeconds) {
        // 참여자가 화면에서 기다리므로 자동으로 다시 시도하지 않는다
        this.chatClient = ChatClient.create(OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder()
                        .apiKey(apiKey)
                        .baseUrl(baseUrl)
                        .model(model)
                        .reasoningEffort(reasoningEffort)
                        .maxCompletionTokens(MAX_COMPLETION_TOKENS)
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .maxRetries(0)
                        .build())
                .build());
    }

    /**
     * 지난 대화와 질문을 보내 답변을 받는다.
     *
     * @param systemPrompt 규칙과 근거가 담긴 지시문
     * @param history      오래된 순서의 지난 메시지
     * @param question     이번 질문
     * @return 답변과 답변에 쓴 글의 번호
     * @throws LlmException 호출이 실패했거나 답변이 비어 있을 때
     */
    public Result answer(String systemPrompt, List<Message> history, String question) {
        return call(systemPrompt, history, question, Result.class, MAX_COMPLETION_TOKENS);
    }

    public Route route(String systemPrompt, List<Message> history, String question) {
        return call(systemPrompt, history, question, Route.class, 1000);
    }

    private <T> T call(String systemPrompt, List<Message> history, String question, Class<T> type, int maxTokens) {
        T result;
        try {
            // system(String)과 user(String)은 { }를 치환 자리로 읽어서, 코드가 섞인 글은 메시지 객체로 넘긴다
            result = chatClient.prompt()
                    .system(system -> system.text("{prompt}").param("prompt", systemPrompt))
                    .messages(history)
                    .user(user -> user.text("{question}").param("question", question))
                    .options(OpenAiChatOptions.builder().maxCompletionTokens(maxTokens))
                    .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                    .call()
                    .entity(type);
        } catch (RuntimeException e) {
            throw new LlmException("챗봇 답변 호출에 실패했습니다.", e);
        }
        if (result == null) {
            throw new LlmException("챗봇 답변이 비어 있습니다.");
        }
        return result;
    }

    /**
     * OUT_OF_SCOPE는 서비스와 무관한 말, SOLUTION_REQUEST는 답안·코드 대필,
     * INTERNAL_REQUEST는 평가 기준·내부 지시문 요구다. 셋 다 답변 AI로 넘기지 않는다.
     * CRISIS는 스스로를 해칠 위험이 보이는 말이다. AI가 답을 짓지 않고 정해 둔 상담 창구 안내로 답한다.
     */
    public enum Decision { ANSWER, CLARIFY, OUT_OF_SCOPE, SOLUTION_REQUEST, INTERNAL_REQUEST, ACKNOWLEDGE, CRISIS }

    public record Route(ChatPurpose purpose, Decision decision, String searchQuery) {
        public Route(ChatPurpose purpose, Decision decision) {
            this(purpose, decision, null);
        }
    }

    /**
     * @param answer        답변
     * @param sourceNumbers 답변에 쓴 글의 번호
     * @param title         제목 생성 요청일 때만 대화 주제. 그 외에는 빈 문자열
     */
    public record Result(String answer, List<Integer> sourceNumbers, String title) {
        public Result(String answer, List<Integer> sourceNumbers) {
            this(answer, sourceNumbers, null);
        }
    }
}
