package com.slop.orot.domain.auth.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Repository
public class RefreshTokenRepository {
    private static final String KEY_PREFIX = "RT:";

    private static final DefaultRedisScript<Long> ROTATE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
                return 1
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final Duration refreshTtl;

    public RefreshTokenRepository(StringRedisTemplate redisTemplate,
                                  @Value("${jwt.refresh-expiration-ms}") long refreshExpirationMs) {
        this.redisTemplate = redisTemplate;
        this.refreshTtl = Duration.ofMillis(refreshExpirationMs);
    }

    /**
     * Refresh Token 저장
     * 같은 회원의 기존 토큰은 덮어쓰며, 토큰 만료 시간과 같은 TTL이 지나면 Redis가 자동 삭제
     *
     * @param memberId     토큰 주인의 회원 ID
     * @param refreshToken 저장할 Refresh Token
     *
     */
    public void save(Long memberId, String refreshToken) {
        redisTemplate.opsForValue().set(createKey(memberId), refreshToken, refreshTtl);
    }

    /**
     * Refresh Token 교체
     * 저장된 값이 기존 토큰과 같을 때만 새 토큰으로 교체하며, 확인과 교체를 한 번에 Redis에서 처리
     * 로그아웃으로 삭제됐거나 다른 요청이 교체한 경우에는 교체하지 않는다.
     *
     * @param memberId 토큰 주인의 회원 ID
     * @param oldToken 현재 저장돼 있어야 하는 Refresh Token
     * @param newToken 새로 저장할 Refresh Token
     * @return 교체했으면 true, 저장된 값이 달라서 교체하지 않았으면 false
     * */
    public boolean rotate(Long memberId, String oldToken, String newToken) {
        Long result = redisTemplate.execute(
                ROTATE_SCRIPT,
                List.of(createKey(memberId)),
                oldToken, newToken,
                String.valueOf(refreshTtl.toMillis()));

        return Long.valueOf(1L).equals(result);
    }

    /**
     * 저장된 Refresh Token 조회
     *
     * @param memberId 조회할 회원 ID
     * @return 저장된 토큰, 없거나 만료되었으면 빈 Optional
     *
     */
    public Optional<String> findByMemberId(Long memberId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(createKey(memberId)));
    }

    /**
     * 저장된 Refresh Token 삭제 (로그아웃 시 사용)
     *
     * @param memberId 삭제할 회원 ID
     *
     */
    public void delete(Long memberId) {
        redisTemplate.delete(createKey(memberId));
    }

    private String createKey(Long memberId) {
        return KEY_PREFIX + memberId;
    }
}
