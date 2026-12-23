package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.dto.GrowthSummaryResponse;
import com.slop.orot.domain.statistics.repository.GrowthSummaryLock;
import com.slop.orot.domain.statistics.support.GrowthSummaryPromptBuilder;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai_external.GrowthSummaryAiClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;


@Slf4j
@Service
public class GrowthSummaryService {

    private final GrowthSummaryDataService data;
    private final GrowthSummaryLock lock;
    private final GrowthSummaryPromptBuilder prompts;
    private final GrowthSummaryAiClient aiClient;

    public GrowthSummaryService(GrowthSummaryDataService data, GrowthSummaryLock lock,
                                GrowthSummaryPromptBuilder prompts, GrowthSummaryAiClient aiClient) {
        this.data = data;
        this.lock = lock;
        this.prompts = prompts;
        this.aiClient = aiClient;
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
            String summary = aiClient.generate(prompts.systemPrompt(),
                    prompts.userPrompt(input.current(), input.history(), input.recent()));
            if (summary == null || summary.isBlank() || summary.length() > 6000) {
                throw new IllegalArgumentException("성장 요약 응답 형식이 올바르지 않습니다.");
            }
            return summary.strip();
        } catch (LlmException | IllegalArgumentException e) {
            log.warn("OpenAI 성장 요약 생성에 실패했습니다.", e);
            throw new BusinessException(ErrorCode.GROWTH_SUMMARY_FAILED);
        }
    }
}
