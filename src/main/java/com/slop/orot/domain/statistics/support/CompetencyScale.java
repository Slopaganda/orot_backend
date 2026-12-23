package com.slop.orot.domain.statistics.support;

public final class CompetencyScale {

    private static final int[] LEVEL_THRESHOLDS = {0, 1000, 2000, 3000, 4000, 5000, 6000, 7500, 9000, 10000};

    private CompetencyScale() { }

    public static double displayScore(int internalScore) {
        return Math.min(100, internalScore / 100.0);
    }

    public static int level(int internalScore, boolean evaluated) {
        if (!evaluated) {
            return 0;
        }
        for (int i = LEVEL_THRESHOLDS.length - 1; i >= 0; i--) {
            if (internalScore >= LEVEL_THRESHOLDS[i]) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException("숙련도는 0 이상이어야 합니다.");
    }

    public static Integer nextLevel(int internalScore, boolean evaluated) {
        int current = level(internalScore, evaluated);
        return current == LEVEL_THRESHOLDS.length ? null : current + 1;
    }

    public static Double nextLevelScore(int internalScore, boolean evaluated) {
        int current = level(internalScore, evaluated);
        return current == LEVEL_THRESHOLDS.length ? null : LEVEL_THRESHOLDS[current] / 100.0;
    }

    public static double remainingScore(int internalScore, boolean evaluated) {
        int current = level(internalScore, evaluated);
        return current == LEVEL_THRESHOLDS.length ? 0
                : Math.max(0, LEVEL_THRESHOLDS[current] - internalScore) / 100.0;
    }
}
