package com.slop.orot.infra.ai_external;

import com.slop.orot.infra.ai.LlmException;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * Spring AI로 OpenAI를 불러 답변을 record로 받는다.
 * 기업 문제 AI 평가(EVAL)와 문제 분야·태그 추천(PROB)에서 쓴다.
 * 연습 문제용 LlmClient(LM Studio)와는 따로 둔다.
 * */
@Component
public class StructuredChatClient {

    private final ChatClient chatClient;

    public StructuredChatClient(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    /**
     * 모델을 골라 한 번 호출하고 답변을 type으로 바꾼다. 온도는 0으로 고정한다.
     * type의 JSON schema를 OpenAI 구조화 출력(response_format=json_schema)으로 보내 답변 형식을 강제한다.
     *
     * @param model        호출할 모델 이름
     * @param systemPrompt 시스템 프롬프트
     * @param userPrompt   사용자 프롬프트
     * @param type         답변을 담을 record 타입
     * @return 답변과 실제로 답한 모델 이름
     * @throws LlmException 호출이 실패했거나 답변을 type으로 바꾸지 못했을 때
     * */
    public <T> StructuredChatResult<T> call(String model, String systemPrompt, String userPrompt, Class<T> type) {
        return call(model, systemPrompt, userPrompt, type,
                OpenAiChatOptions.builder().model(model).temperature(0.0));
    }

    // 요청별 시간·출력 제한이다. SDK 재시도 횟수는 클라이언트를 생성할 때 설정한다.
    public <T> StructuredChatResult<T> call(String model, String systemPrompt, String userPrompt, Class<T> type,
                                           Duration timeout, int maxTokens) {
        return call(model, systemPrompt, userPrompt, type, OpenAiChatOptions.builder()
                .model(model).temperature(0.0).timeout(timeout).maxCompletionTokens(maxTokens));
    }

    private <T> StructuredChatResult<T> call(String model, String systemPrompt, String userPrompt, Class<T> type,
                                            OpenAiChatOptions.Builder options) {
        ResponseEntity<ChatResponse, T> response;
        try {
            response = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userPrompt)
                    .options(options)
                    .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                    .call()
                    .responseEntity(type);
        } catch (RuntimeException e) {
            throw new LlmException("OpenAI 호출에 실패했습니다. model=" + model, e);
        }

        T entity = response.entity();
        if (entity == null) {
            throw new LlmException("OpenAI 답변이 비어 있습니다. model=" + model);
        }
        return new StructuredChatResult<>(entity, answeredModel(response.response(), model));
    }

    // 답변 메타데이터의 모델 이름(예: gpt-4o-2024-08-06)을 쓰고, 없으면 요청한 이름을 쓴다.
    private static String answeredModel(ChatResponse chatResponse, String requestedModel) {
        if (chatResponse == null) {
            return requestedModel;
        }
        String model = chatResponse.getMetadata().getModel();
        return StringUtils.hasText(model) ? model : requestedModel;
    }
}
