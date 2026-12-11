package com.slop.orot.domain.auth.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Repository
@RequiredArgsConstructor
public class EmailVerificationRepository {

    /** 인증번호 확인 결과 */
    public enum VerifyResult { SUCCESS, EXPIRED, MISMATCH, ATTEMPTS_EXCEEDED }

    public static final Duration CODE_TTL = Duration.ofMinutes(5);

    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    private static final Duration COOLDOWN = Duration.ofMinutes(1);
    private static final Duration SEND_COUNT_TTL = Duration.ofHours(1);
    private static final int MAX_SEND_COUNT = 5;
    private static final int MAX_ATTEMPTS = 5;

    // 1분 안에 다시 요청했거나 1시간안에 5번을 넘으면 0, 보내도 되면 기록하고 1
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

    // 이전 인증번호와 틀린 횟수를 지우고 새 인증번호를 저장
    private static final DefaultRedisScript<Long> SAVE_CODE_SCRIPT = new DefaultRedisScript<>("""
            redis.call('DEL', KEYS[1])
            redis.call('HSET', KEYS[1], 'code', ARGV[1], 'attempts', '0')
            redis.call('PEXPIRE', KEYS[1], ARGV[2])
            return 1
            """, Long.class);


    // 0: 만료, 1: 성공(번호를 지우고 인증 토큰 저장), 2: 틀림, 3: 틀린 횟수 초과(번호를 지움)
    private static final DefaultRedisScript<Long> VERIFY_SCRIPT = new DefaultRedisScript<>("""
            local code = redis.call('HGET', KEYS[1], 'code')
            if not code then
                return 0
            end
            if code == ARGV[1] then
                redis.call('DEL', KEYS[1])
                redis.call('SET', KEYS[2], ARGV[2], 'PX', ARGV[3])
                return 1
            end
            if redis.call('HINCRBY', KEYS[1], 'attempts', 1) >= tonumber(ARGV[4]) then
                redis.call('DEL', KEYS[1])
                return 3
            end
            return 2
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    /**
     * 인증번호 발송 기회를 얻는다.
     * 동시에 여러 번 요청해도 한 번만 성공하도록 확인과 기록을 Redis에서 한 번에 처리한다.
     *
     * @param email 인증번호를 받을 이메일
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
     * 인증번호 저장. 이전에 보낸 번호는 더 쓸 수 없다.
     *
     * @param email 인증번호를 받을 이메일
     * @param code 6자리 인증번호
     * */
    public void saveCode(String email, String code) {
        redisTemplate.execute(
                SAVE_CODE_SCRIPT,
                List.of(codeKey(email)),
                code, String.valueOf(CODE_TTL.toMillis()));
    }

    /**
     * 메일 발송에 실패했을 때 저장한 번호와 1분 대기를 지워 바로 다시 요청할 수 있게 한다.
     *
     * @param email 발송에 실패한 이메일
     * */
    public void cancelSend(String email) {
        redisTemplate.delete(List.of(codeKey(email), cooldownKey(email)));
    }


    /**
     * 인증번호를 확인하고, 맞으면 가입할 때 쓸 인증 토큰을 저장한다.
     *
     * @param email 인증할 이메일
     * @param code  사용자가 입력한 인증번호
     * @param token 인증에 성공하면 저장할 토큰
     * @return 확인 결과
     * */
    public VerifyResult verifyCode(String email, String code, String token) {
        Long result = redisTemplate.execute(
                VERIFY_SCRIPT,
                List.of(codeKey(email), tokenKey(email)),
                code, token,
                String.valueOf(TOKEN_TTL.toMillis()),
                String.valueOf(MAX_ATTEMPTS));

        if (result == null) return VerifyResult.EXPIRED;

        return switch (result.intValue()) {
            case 1 -> VerifyResult.SUCCESS;
            case 2 -> VerifyResult.MISMATCH;
            case 3 -> VerifyResult.ATTEMPTS_EXCEEDED;
            default -> VerifyResult.EXPIRED;
        };
    }

    /**
     * 이메일 인증을 마쳤는지 확인
     *
     * @param email 가입할 이메일
     * @param token 인증에 성공했을 때 받은 토큰
     * @return 저장된 토큰과 같으면 true
     * */
    public boolean isVerified(String email, String token) {
        String savedToken = redisTemplate.opsForValue().get(tokenKey(email));

        return savedToken != null && savedToken.equals(token);
    }

    /**
     * 가입을 마친 뒤 인증 토큰 삭제
     *
     * @param email 가입한 이메일
     * */
    public void deleteToken(String email) {
        redisTemplate.delete(tokenKey(email));
    }

    private String cooldownKey(String email) {
        return "EV:COOLDOWN:" + normalize(email);
    }

    private String sendCountKey(String email) {
        return "EV:COUNT:" + normalize(email);
    }

    private String codeKey(String email) {
        return "EV:CODE:" + normalize(email);
    }

    private String tokenKey(String email) {
        return "EV:TOKEN:" + normalize(email);
    }

    // 대소문자만 바꿔서 발송 횟수 제한을 피하지 못하게 한다
    private String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
