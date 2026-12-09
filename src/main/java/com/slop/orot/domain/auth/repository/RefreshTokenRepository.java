package com.slop.orot.domain.auth.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;

@Repository
public class RefreshTokenRepository {
    private static final String KEY_PREFIX = "RT:";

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
     * @param memberId 토큰 주인의 회원 ID
     * @param refreshToken 저장할 Refresh Token
     * */
    public void save(Long memberId, String refreshToken) {
        redisTemplate.opsForValue().set(createKey(memberId), refreshToken, refreshTtl);
    }

    /**
     * 저장된 Refresh Token 조회
     *
     * @param memberId 조회할 회원 ID
     * @return 저장된 토큰, 없거나 만료되었으면 빈 Optional
     * */
    public Optional<String> findByMemberId(Long memberId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(createKey(memberId)));
    }

    /**
     * 저장된 Refresh Token 삭제 (로그아웃 시 사용)
     *
     * @param memberId 삭제할 회원 ID
     * */
    public void delete(Long memberId) {
        redisTemplate.delete(createKey(memberId));
    }

    private String createKey(Long memberId) {
        return KEY_PREFIX + memberId;
    }
}
