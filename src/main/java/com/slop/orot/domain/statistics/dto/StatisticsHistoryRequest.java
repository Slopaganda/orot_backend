package com.slop.orot.domain.statistics.dto;

public record StatisticsHistoryRequest(HistoryPeriod period) {
    public StatisticsHistoryRequest {
        period = period == null ? HistoryPeriod.MONTH : period;
    }
}
