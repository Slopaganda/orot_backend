package com.slop.orot.infra.ai;

// LLM 호출이 실패했거나 쓸 수 없는 답변이 왔을 때 던진다.
public class LlmException extends RuntimeException {

    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
