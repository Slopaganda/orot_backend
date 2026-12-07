package com.slop.orot.global.jwt;

import com.slop.orot.domain.member.entity.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JwtProvider {

    private final SecretKey secretKey;
    private final long accessExpirationMs;

    public JwtProvider(@Value("${jwt.secret}") String secret,
                       @Value("${jwt.access-expiration-ms}") long accessExpirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessExpirationMs = accessExpirationMs;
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

}
