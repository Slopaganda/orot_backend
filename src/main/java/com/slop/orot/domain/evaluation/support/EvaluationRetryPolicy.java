package com.slop.orot.domain.evaluation.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * [EVAL-001] 실패한 평가를 언제 몇 번 더 시도할지 정한다.
 * 기본값은 처음 2번, 20분 뒤 2번, 그 1시간 뒤 1번이다. 한 묶음 안에서는 1분마다 다시 시도한다.
 * 몇 번째 묶음인지는 따로 저장하지 않고 누적 실패 횟수로 안다. 관리자 재시도는 묶음 하나로 끝난다.
 * */
@Component
public class EvaluationRetryPolicy {

    // 누적 실패가 minFailures 이상 maxFailures 미만이면, 마지막 실패에서 delay만큼 지난 뒤 다시 시도한다.
    public record Wait(int minFailures, int maxFailures, Duration delay) {
    }

    private final List<Wait> waits;
    private final int totalAttempts;
    private final int adminAttempts;

    /**
     * @param attempts      묶음마다 시도할 횟수
     * @param delaysMinutes 묶음 사이에 기다리는 시간(분). attempts보다 하나 적어야 한다
     * @param adminAttempts 관리자가 재시도했을 때 시도할 횟수
     * @throws IllegalArgumentException 개수가 맞지 않거나 1보다 작은 값이 있을 때
     * */
    public EvaluationRetryPolicy(
            @Value("${company.evaluation.retry-attempts}") List<Integer> attempts,
            @Value("${company.evaluation.retry-delays-minutes}") List<Integer> delaysMinutes,
            @Value("${company.evaluation.admin-retry-attempts}") int adminAttempts) {
        if (attempts.isEmpty() || delaysMinutes.size() != attempts.size() - 1 || adminAttempts < 1
                || attempts.stream().anyMatch(n -> n < 1) || delaysMinutes.stream().anyMatch(n -> n < 1)) {
            throw new IllegalArgumentException("평가 재시도 설정이 잘못됐습니다. 대기 시간은 시도 묶음보다 하나 적어야 합니다.");
        }
        List<Wait> waits = new ArrayList<>();
        int failures = 0;
        for (int i = 0; i < delaysMinutes.size(); i++) {
            failures += attempts.get(i);
            waits.add(new Wait(failures, failures + attempts.get(i + 1), Duration.ofMinutes(delaysMinutes.get(i))));
        }
        this.waits = List.copyOf(waits);
        this.totalAttempts = failures + attempts.getLast();
        this.adminAttempts = adminAttempts;
    }

    public List<Wait> waits() {
        return waits;
    }

    /**
     * @param failures 누적 실패 횟수
     * @param byAdmin  관리자가 재시도한 평가인지
     * @return 지금 묶음의 시도를 다 써서 멈춰야 하면 true
     * */
    public boolean isExhausted(int failures, boolean byAdmin) {
        if (byAdmin) {
            return failures >= adminAttempts;
        }
        return failures >= totalAttempts || waits.stream().anyMatch(wait -> wait.minFailures() == failures);
    }
}
