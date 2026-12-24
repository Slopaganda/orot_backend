package com.slop.orot.infra.ai;

import java.time.Duration;
import java.util.Map;

public interface LlmClient {

    /**
     * LLM에 지시문과 입력을 보내고, 정해 준 모양의 JSON 답변을 받는다.
     * LLM 서버가 답변을 그 모양으로만 내보내므로, 괄호가 깨지거나 값이 빠진 JSON이 오지 않는다.
     *
     * @param systemPrompt 역할과 규칙을 적은 지시문
     * @param userPrompt 이번 요청의 입력
     * @param responseSchema 답변이 지켜야 할 모양(JSON 스키마)
     * @return LLM이 쓴 JSON 답변 글
     * @throws LlmTimeoutException 연결하거나 답을 받는 데 정해진 시간을 넘겼을 때
     * @throws LlmException 호출에 실패했거나, 답변이 비었거나, 답변이 중간에 잘렸을 때
     * */
    String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema);

    /**
     * 답을 고르는 무작위 정도를 따로 정해서 LLM을 부른다.
     * 채점처럼 같은 입력에 같은 답을 받아야 할 때 쓴다.
     *
     * @param temperature 0이면 같은 입력에 같은 답을 고르고, 클수록 답이 달라진다
     * @see #complete(String, String, Map)
     * */
    String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema, double temperature);

    /**
     * 답변 길이 한도와 기다릴 시간을 따로 정해서 LLM을 부른다.
     * 문제 생성처럼 채점보다 길고 오래 걸리는 답을 받아야 할 때 쓴다.
     *
     * @param maxTokens 답변에 쓸 수 있는 최대 토큰 수(생각 단계 포함)
     * @param timeout 답을 기다릴 최대 시간
     * @see #complete(String, String, Map)
     * */
    String complete(String systemPrompt, String userPrompt, Map<String, Object> responseSchema,
                    int maxTokens, Duration timeout);
}
