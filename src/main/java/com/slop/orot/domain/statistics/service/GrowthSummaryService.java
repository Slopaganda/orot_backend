package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.dto.GrowthSummaryResponse;
import com.slop.orot.domain.statistics.repository.GrowthSummaryLock;
import com.slop.orot.domain.statistics.support.GrowthSummaryPromptBuilder;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai.LlmException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Service
public class GrowthSummaryService {

    private static final Map<String, Object> SCHEMA = Map.of("type", "object", "additionalProperties", false,
            "required", new String[]{"summary"}, "properties",
            Map.of("summary", Map.of("type", "string", "minLength", 1, "maxLength", 6000)));

    private final GrowthSummaryDataService data;
    private final GrowthSummaryLock lock;
    private final GrowthSummaryPromptBuilder prompts;
    private final LlmClient llm;
    private final JsonMapper jsonMapper;
    private final Duration timeout;

    public GrowthSummaryService(GrowthSummaryDataService data, GrowthSummaryLock lock,
                                GrowthSummaryPromptBuilder prompts, LlmClient llm, JsonMapper jsonMapper,
                                @Value("${statistics.growth.timeout-seconds:45}") long timeoutSeconds) {
        if (timeoutSeconds < 1 || timeoutSeconds > 60) {
            throw new IllegalArgumentException("성장 요약 대기 시간은 1~60초여야 합니다.");
        }
        this.data = data;
        this.lock = lock;
        this.prompts = prompts;
        this.llm = llm;
        this.jsonMapper = jsonMapper;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    public GrowthSummaryResponse get(Long memberId) {
        return data.get(memberId);
    }

    // 외부 호출 동안 DB 연결과 사용자 행 잠금을 유지하지 않는다.
    public GrowthSummaryResponse generate(Long memberId) {
        if (memberId == null) { throw new BusinessException(ErrorCode.UNAUTHORIZED); }
        String token;
        try {
            token = lock.acquire(memberId);
        } catch (DataAccessException e) {
            throw new BusinessException(ErrorCode.GROWTH_SUMMARY_FAILED);
        }
        if (token == null) { throw new BusinessException(ErrorCode.GROWTH_SUMMARY_IN_PROGRESS); }
        try {
            var input = data.prepare(memberId);
            String text = generateText(input);
            return data.save(memberId, token, input.current().evaluationCounts().evaluatedCount(), text);
        } finally {
            try {
                lock.release(memberId, token);
            } catch (DataAccessException e) {
                // 예약은 자동 만료된다. 해제 오류로 성공한 저장을 실패로 바꾸지 않는다.
                log.warn("성장 요약 예약 해제에 실패했습니다. memberId={}", memberId);
            }
        }
    }

    private String generateText(GrowthSummaryDataService.Input input) {
        try {
            String answer = llm.complete(prompts.systemPrompt(),
                    prompts.userPrompt(input.current(), input.history(), input.recent()), SCHEMA, 3000, timeout);
            var root = jsonMapper.readTree(answer);
            var summary = root == null ? null : root.get("summary");
            if (summary == null || !summary.isString() || summary.asString().isBlank()
                    || summary.asString().length() > 6000) {
                throw new IllegalArgumentException("성장 요약 응답 형식이 올바르지 않습니다.");
            }
            return summary.asString().strip();
        } catch (LlmException | IllegalArgumentException | JacksonException e) {
            log.warn("성장 요약 생성에 실패했습니다. cause={}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.GROWTH_SUMMARY_FAILED);
        }
    }
}
