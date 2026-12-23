package com.slop.orot.domain.statistics.support;

public record StatisticsRecoveryResult(int attemptedUsers, int failedUsers, boolean completed) { }
