package com.slop.orot.domain.statistics.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class GrowthSummaryLock {

    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> RENEW = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return 0
            """, Long.class);
    private final StringRedisTemplate redis;

    // LLM 최대 대기(60초)보다 길게 예약한다. 프로세스가 종료돼도 예약은 만료된다.
    public String acquire(Long memberId) {
        String token = UUID.randomUUID().toString();
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(memberId), token, Duration.ofMinutes(2)))
                ? token : null;
    }

    public boolean renewForSave(Long memberId, String token) {
        // 소유권 확인과 갱신을 한 번에 처리한다. 저장 트랜잭션 제한(30초)보다 넉넉히 유지한다.
        return Long.valueOf(1).equals(redis.execute(RENEW, List.of(key(memberId)), token, "120000"));
    }

    public void release(Long memberId, String token) {
        redis.execute(RELEASE, List.of(key(memberId)), token);
    }

    private String key(Long memberId) {
        return "statistics:growth:member:" + memberId;
    }
}
