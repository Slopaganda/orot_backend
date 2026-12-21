package com.slop.orot.domain.auth.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 비밀번호 재설정 토큰과 요청 횟수 제한을 Redis에 저장한다.
 * - PR:TOKEN:{token}   토큰 → 회원 ID (유효 시간 후 자동 삭제)
 * - PR:MEMBER:{id}     회원의 현재 토큰. 새로 요청하면 이전 토큰을 지우는 데 쓴다
 * - PR:COOLDOWN:{email}, PR:COUNT:{email}  발송 횟수 제한
 */
@Repository
public class PasswordResetRepository {

    private static final String TOKEN_PREFIX = "PR:TOKEN:";
    private static final String MEMBER_PREFIX = "PR:MEMBER:";
    private static final Duration COOLDOWN = Duration.ofMinutes(1);
    private static final Duration SEND_COUNT_TTL = Duration.ofHours(1);
    private static final int MAX_SEND_COUNT = 5;

    // 1분 안에 다시 요청했거나 1시간 안에 5번을 넘으면 0, 보내도 되면 기록하고 1
    private static final DefaultRedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 1 then
                return 0
            end
            if tonumber(redis.call('GET', KEYS[2]) or '0') >= tonumber(ARGV[1]) then
                return 0
            end
            redis.call('SET', KEYS[1], '1', 'PX', ARGV[2])
            if redis.call('INCR', KEYS[2]) == 1 then
                redis.call('PEXPIRE', KEYS[2], ARGV[3])
            end
            return 1
            """, Long.class);

    // 이 회원의 이전 토큰을 지우고 새 토큰을 저장한다. 회원당 유효한 토큰은 하나뿐이다
    private static final DefaultRedisScript<Long> SAVE_SCRIPT = new DefaultRedisScript<>("""
            local old = redis.call('GET', KEYS[1])
            if old then
                redis.call('DEL', ARGV[4] .. old)
            end
            redis.call('SET', ARGV[4] .. ARGV[1], ARGV[2], 'PX', ARGV[3])
            redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[3])
            return 1
            """, Long.class);

    // 메일 발송에 실패했을 때 방금 저장한 토큰을 지운다. 그사이 새로 만든 토큰은 지우지 않는다
    private static final DefaultRedisScript<Long> DELETE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                redis.call('DEL', KEYS[1])
            end
            return redis.call('DEL', ARGV[2] .. ARGV[1])
            """, Long.class);

    // 토큰을 읽으면서 지운다. 같은 토큰으로 동시에 요청해도 한 번만 성공한다
    private static final DefaultRedisScript<String> CONSUME_SCRIPT = new DefaultRedisScript<>("""
            local memberId = redis.call('GET', KEYS[1])
            if not memberId then
                return false
            end
            redis.call('DEL', KEYS[1])
            local memberKey = ARGV[1] .. memberId
            if redis.call('GET', memberKey) == ARGV[2] then
                redis.call('DEL', memberKey)
            end
            return memberId
            """, String.class);

    private final StringRedisTemplate redisTemplate;
    private final Duration tokenTtl;

    public PasswordResetRepository(StringRedisTemplate redisTemplate,
                                   @Value("${password-reset.token-ttl-minutes}") long tokenTtlMinutes) {
        this.redisTemplate = redisTemplate;
        this.tokenTtl = Duration.ofMinutes(tokenTtlMinutes);
    }

    /**
     * 재설정 메일을 보낼 수 있는지 확인하고 요청을 기록한다.
     * 이메일마다 1분에 1번, 1시간에 5번까지다. 확인과 기록을 Redis에서 한 번에 처리한다.
     *
     * @param email 재설정을 요청한 이메일
     * @return 보내도 되면 true, 너무 자주 요청했으면 false
     * */
    public boolean reserveSend(String email) {
        Long result = redisTemplate.execute(
                RESERVE_SCRIPT,
                List.of(cooldownKey(email), sendCountKey(email)),
                String.valueOf(MAX_SEND_COUNT),
                String.valueOf(COOLDOWN.toMillis()),
                String.valueOf(SEND_COUNT_TTL.toMillis()));

        return Long.valueOf(1L).equals(result);
    }

    /**
     * 재설정 토큰을 저장한다. 같은 회원의 이전 토큰은 더 쓸 수 없다.
     *
     * @param memberId 재설정할 회원 ID
     * @param token    메일 링크에 담을 토큰
     * */
    public void saveToken(Long memberId, String token) {
        redisTemplate.execute(
                SAVE_SCRIPT,
                List.of(memberKey(memberId)),
                token, String.valueOf(memberId),
                String.valueOf(tokenTtl.toMillis()), TOKEN_PREFIX);
    }

    /**
     * 저장한 토큰을 지운다. 메일 발송에 실패했을 때 쓴다.
     *
     * @param memberId 토큰의 주인
     * @param token    지울 토큰
     * */
    public void deleteToken(Long memberId, String token) {
        redisTemplate.execute(
                DELETE_SCRIPT,
                List.of(memberKey(memberId)),
                token, TOKEN_PREFIX);
    }

    /**
     * 토큰을 확인하고 바로 지운다. 한 번 쓴 토큰은 다시 쓸 수 없다.
     *
     * @param token 메일 링크로 받은 토큰
     * @return 토큰 주인의 회원 ID. 없거나 만료됐거나 이미 썼으면 빈 값
     * */
    public Optional<Long> consumeToken(String token) {
        String memberId = redisTemplate.execute(
                CONSUME_SCRIPT,
                List.of(tokenKey(token)),
                MEMBER_PREFIX, token);

        return Optional.ofNullable(memberId).map(Long::valueOf);
    }

    private String tokenKey(String token) {
        return TOKEN_PREFIX + token;
    }

    private String memberKey(Long memberId) {
        return MEMBER_PREFIX + memberId;
    }

    private String cooldownKey(String email) {
        return "PR:COOLDOWN:" + normalize(email);
    }

    private String sendCountKey(String email) {
        return "PR:COUNT:" + normalize(email);
    }

    // 대소문자만 바꿔서 발송 횟수 제한을 피하지 못하게 한다
    private String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
