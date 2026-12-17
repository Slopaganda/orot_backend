package com.slop.orot.global.jwt;

import com.slop.orot.domain.member.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtProvider {

    private final SecretKey secretKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtProvider(@Value("${jwt.secret}") String secret,
                       @Value("${jwt.access-expiration-ms}") long accessExpirationMs,
                       @Value("${jwt.refresh-expiration-ms}") long refreshExpirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /**
     * Access Token 발급
     * 토큰에는 회원 ID(subject)와 역할(role)이 담기며, 설정된 만료 시간이 지나면 무효가 된다.
     *
     * @param memberId 토큰 주인의 회원 ID
     * @param role 회원 역할(USER, COMPANY, ADMIN)
     * @return 서명된 JWT 문자열
     * */
    public String createAccessToken(Long memberId, Role role) {
        Date now = new Date();

        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim("role", role.name())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessExpirationMs))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 토큰의 서명과 만료 시간을 검증
     *
     * @param token JWT 문자열
     * @return 유효하면 true, 위조/만료/형식 오류이면 false
     * */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 토큰에서 회원 ID 꺼냄
     *
     * @param token 검증된 JWT 문자열
     * @return 회원 ID
     * */
    public Long getMemberId(String token) {
        return Long.valueOf(parseClaims(token).getSubject());
    }

    /**
     * 토큰에서 회원 역할을 꺼냄
     *
     * @param token 검증된 JWT 문자열
     * @return 회원 역할
     * */
    public Role getRole(String token) {
        return Role.valueOf(parseClaims(token).get("role", String.class));
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Refresh Token 발급
     * 토큰에는 회원 ID(subject)와 종류(type)만 담기며, role은 안담김
     * Access Token 재발급 때 DB에서 최신 역할을 다시 조회하기 위함
     * jti(고유 번호)를 넣어 같은 초에 발급해도 토큰이 서로 달라지게 한다.
     *
     * @param memberId 토큰 주인의 회원 ID
     * @return 서명된 Refresh Token 문자열
     * */
    public String createRefreshToken(Long memberId) {
        Date now = new Date();

        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim("type", "refresh")
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + refreshExpirationMs))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 토큰이 Refresh Token인지 확인
     * Refresh Token을 Access Token 자리에 넣어 API를 호출하는 것을 막을 때 사용
     *
     * @param token 검증된 JWT 문자열
     * @return Refresh Token이면 true, Access Token이면 false
     * */
    public boolean isRefreshToken(String token) {
        return "refresh".equals(parseClaims(token).get("type", String.class));
    }
}
