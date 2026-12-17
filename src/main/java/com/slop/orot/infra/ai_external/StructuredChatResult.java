package com.slop.orot.infra.ai_external;

// 구조화된 LLM 답변과 실제로 답한 모델 이름
public record StructuredChatResult<T>(T entity, String modelName) {
}
