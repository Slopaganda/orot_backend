package com.slop.orot.infra.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 호환 채팅 API(/chat/completions)로 LLM을 부른다.
 * 답변의 모양은 response_format(json_schema)으로 정해 준다.
 * LM Studio, Ollama, 외부 LLM이 모두 같은 형식을 받으므로 주소와 모델 이름만 설정으로 바꾸면 된다.
 * */
@Slf4j
@Component
public class ChatCompletionLlmClient implements LlmClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final String FINISH_REASON_LENGTH = "length";
    private static final String RESPONSE_FORMAT_TYPE = "json_schema";
    private static final String RESPONSE_SCHEMA_NAME = "response";
    private static final int MAX_LOGGED_BODY_LENGTH = 1000;

    private final HttpClient httpClient;
    private final String baseUrl;
    private final Duration timeout;
    private final JsonMapper jsonMapper;
    private final String model;
    private final double temperature;
    private final int maxTokens;

    public ChatCompletionLlmClient(
            @Value("${llm.base-url}") String baseUrl,
            @Value("${llm.model}") String model,
            @Value("${llm.temperature}") double temperature,
            @Value("${llm.max-tokens}") int maxTokens,
            @Value("${llm.timeout-seconds}") long timeoutSeconds,
            JsonMapper jsonMapper
            ) {
        // 로컬 LLM 서버는 HTTP/2 전환 요청을 받지 못하는 경우가 있어 HTTP/1.1로 고정한다.
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        this.baseUrl = baseUrl;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.jsonMapper = jsonMapper;
        this.model = model;
        this.temperature = temperature;
        this.maxTokens = maxTokens;
    }

    @Override
    public String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema) {
        return complete(systemPrompt, userPrompt, responseSchema, temperature);
    }

    @Override
    public String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema, double temperature) {
        return complete(systemPrompt, userPrompt, responseSchema, temperature, maxTokens, timeout);
    }

    @Override
    public String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema,
                           int maxTokens, Duration timeout) {
        return complete(systemPrompt, userPrompt, responseSchema, temperature, maxTokens, timeout);
    }

    private String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema,
                            double temperature, int maxTokens, Duration timeout) {
        ChatCompletionRequest request = new ChatCompletionRequest(model, temperature, maxTokens, false,
                List.of(new RequestMessage("system", systemPrompt), new RequestMessage("user", userPrompt)),
                new ResponseFormat(RESPONSE_FORMAT_TYPE, new JsonSchemaFormat(RESPONSE_SCHEMA_NAME, true, responseSchema)));

        ChatCompletionResponse response = send(request, timeout);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new LlmException("LLM 답변이 비어 있습니다.");
        }

        Choice choice = response.choices().get(0);

        // 입력이 모델의 컨텍스트 한도에 가까운지 운영 중에 알 수 있도록 토큰 수를 남긴다.
        log.info("LLM 답변을 받았습니다. model={}, finishReason={}, {}", model, choice.finishReason(), usageOf(response));

        // 최대 토큰에서 끊긴 답변은 형식이 깨져 있으므로 쓰지 않는다.
        if (FINISH_REASON_LENGTH.equals(choice.finishReason())) {
            throw new LlmException("LLM 답변이 최대 길이에서 잘렸습니다. " + usageOf(response));
        }

        String answer = answerOf(choice.message());

        if (answer == null) {
            throw new LlmException("LLM 답변이 비어 있습니다.");
        }

        return answer;
    }

    private String usageOf(ChatCompletionResponse response) {
        Usage usage = response.usage();
        if (usage == null) {
            return "usage=없음";
        }

        return "promptTokens=" + usage.promptTokens() + ", completionTokens=" + usage.completionTokens();
    }

    // 답변 전에 생각 단계를 거치는 모델(qwen4 등)은 모양을 정해 주면 답을 content가 아니라 reasoning_content에 쓴다.
    // (LM Studio에서 확인) 그래서 content가 비어 있으면 reasoning_content를 답으로 쓴다.
    private String answerOf(ResponseMessage message) {
        if (message == null) {
            return null;
        }

        if (message.content() != null && !message.content().isBlank()) {
            return message.content();
        }

        if (message.reasoningContent() != null && !message.reasoningContent().isBlank()) {
            return message.reasoningContent();
        }

        return null;
    }

    // 한글이 깨지지 않도록 요청과 응답을 UTF-8 바이트로 주고받는다.
    private ChatCompletionResponse send(ChatCompletionRequest request, Duration timeout) {
        try {
            byte[] responseBody = restClientFor(timeout).post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonMapper.writeValueAsBytes(request))
                    .retrieve()
                    .body(byte[].class);

            return jsonMapper.readValue(responseBody, ChatCompletionResponse.class);
        } catch (RestClientException | JacksonException e) {
            if (isTimeout(e)) {
                throw new LlmTimeoutException("LLM이 정해진 시간 안에 답하지 않았습니다.", e);
            }

            // 컨텍스트 한도 초과처럼 LLM 서버가 거절한 이유는 응답 본문에만 있어서 함께 남긴다.
            if (e instanceof RestClientResponseException responseException) {
                throw new LlmException("LLM 호출에 실패했습니다. status=" + responseException.getStatusCode().value()
                        + ", body=" + abbreviate(responseException.getResponseBodyAsString()), e);
            }

            throw new LlmException("LLM 호출에 실패했습니다.", e);
        }
    }

    // 기다릴 시간이 부를 때마다 다를 수 있어서(문제 생성은 남은 시간만큼 기다린다) RestClient를 부를 때마다 만든다.
    // 시간마다 만들어 보관하면 남은 시간 값마다 하나씩 쌓여 지워지지 않는다.
    // 연결을 맺고 다시 쓰는 일은 함께 쓰는 httpClient가 하므로, RestClient를 새로 만드는 비용은 LLM 호출에 비해 아주 작다.
    private RestClient restClientFor(Duration timeout) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    private static String abbreviate(String text) {
        if (text == null || text.length() <= MAX_LOGGED_BODY_LENGTH) {
            return text;
        }

        return text.substring(0, MAX_LOGGED_BODY_LENGTH) + "...(" + text.length() + "자)";
    }

    // 연결 시간 초과와 응답 시간 초과는 모두 HttpTimeoutException으로 온다.
    private boolean isTimeout(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException) {
                return true;
            }
        }

        return false;
    }

    record ChatCompletionRequest (
            String model,
            double temperature,
            @JsonProperty("max_tokens") int maxTokens,
            boolean stream,
            List<RequestMessage> messages,
            @JsonProperty("response_format") ResponseFormat responseFormat
            ) { }

    record RequestMessage(String role, String content) { }

    record ResponseFormat(String type, @JsonProperty("json_schema") JsonSchemaFormat jsonSchema) { }

    record JsonSchemaFormat(String name, boolean strict, Map<String, Object> schema) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatCompletionResponse(List<Choice> choices, Usage usage) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Usage(@JsonProperty("prompt_tokens") Integer promptTokens,
                 @JsonProperty("completion_tokens") Integer completionTokens) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(ResponseMessage message, @JsonProperty("finish_reason") String finishReason) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ResponseMessage(String content, @JsonProperty("reasoning_content") String reasoningContent) { }
}
