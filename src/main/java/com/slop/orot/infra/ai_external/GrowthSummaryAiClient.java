package com.slop.orot.infra.ai_external;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class GrowthSummaryAiClient {

    private final StructuredChatClient client;
    private final String model;
    private final Duration timeout;

    public GrowthSummaryAiClient(@Value("${spring.ai.openai.chat.api-key:${spring.ai.openai.api-key:}}") String apiKey,
                                 @Value("${spring.ai.openai.chat.base-url:${spring.ai.openai.base-url:https://api.openai.com/v1}}") String baseUrl,
                                 @Value("${llm.models.growth_summary:gpt-4o-mini}") String model,
                                 @Value("${statistics.growth.timeout-seconds:45}") long timeoutSeconds) {
        if (timeoutSeconds < 1 || timeoutSeconds > 60) {
            throw new IllegalArgumentException("성장 요약 대기 시간은 1~60초여야 합니다.");
        }
        this.model = model;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        // SDK 재시도는 클라이언트 생성 시 설정해야 한다. 기업 평가 클라이언트와 분리한다.
        var chatModel = OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                .apiKey(apiKey).baseUrl(baseUrl).model(model).timeout(timeout).maxRetries(0).build()).build();
        this.client = new StructuredChatClient(ChatClient.builder(chatModel));
    }

    public String generate(String systemPrompt, String userPrompt) {
        return client.call(model, systemPrompt, userPrompt, Result.class, timeout, 3000).entity().summary();
    }

    public record Result(String summary) { }
}
