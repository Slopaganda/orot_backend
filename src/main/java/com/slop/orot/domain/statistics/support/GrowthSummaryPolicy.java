package com.slop.orot.domain.statistics.support;

import com.slop.orot.domain.statistics.dto.GrowthSummaryResponse;
import com.slop.orot.domain.statistics.entity.GrowthSummary;

import java.time.LocalDateTime;

public final class GrowthSummaryPolicy {

    private GrowthSummaryPolicy() { }

    public static GrowthSummaryResponse status(GrowthSummary saved, int currentCount, LocalDateTime now) {
        int previousCount = saved == null ? 0 : saved.getEvaluatedCount();
        int required = saved == null ? 3 : Math.addExact(previousCount, 5);
        int remaining = Math.max(0, required - currentCount);
        LocalDateTime nextDay = saved == null ? null : saved.getCreatedAt().toLocalDate().plusDays(1).atStartOfDay();
        boolean dailyLimited = nextDay != null && now.isBefore(nextDay);
        String reason = dailyLimited ? "DAILY_LIMIT"
                : remaining == 0 ? null
                : saved == null ? "FIRST_EVALUATIONS_REQUIRED" : "ADDITIONAL_EVALUATIONS_REQUIRED";
        return new GrowthSummaryResponse(saved == null ? null : saved.getSummary(),
                saved == null ? null : saved.getCreatedAt(), previousCount, currentCount, required, remaining,
                reason == null, reason, dailyLimited ? nextDay : null);
    }
}
