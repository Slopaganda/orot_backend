package com.slop.orot.domain.auth.repository;

import com.slop.orot.domain.auth.dto.PendingSocialSignup;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;

// 가입을 마치지 않은 소셜 로그인 정보를 Redis에 SS:{token} 키로 저장한다
@Repository
@RequiredArgsConstructor
public class SocialSignupRepository {

    public static final Duration TTL = Duration.ofMinutes(30);

    private static final String KEY_PREFIX = "SS:";

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;

    public void save(String token, PendingSocialSignup pending) {
        redisTemplate.opsForValue().set(KEY_PREFIX + token, jsonMapper.writeValueAsString(pending), TTL);
    }

    public Optional<PendingSocialSignup> find(String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + token))
                .map(json -> jsonMapper.readValue(json, PendingSocialSignup.class));
    }

    public void delete(String token) {
        redisTemplate.delete(KEY_PREFIX + token);
    }
}
