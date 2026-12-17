package com.slop.orot.infra.ai;

// LLM 서버에 연결하거나 답을 받는 데 정해진 시간을 넘겼을 때 던진다.
public class LlmTimeoutException extends LlmException {

    public LlmTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
