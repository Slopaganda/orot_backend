package com.slop.orot.infra.ai;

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
}
