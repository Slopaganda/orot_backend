package com.slop.orot.global.jwt;

import com.slop.orot.domain.auth.support.SocialLoginHandler;
import com.slop.orot.domain.auth.support.SocialUserService;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.global.config.SecurityConfig;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JwtAuthenticationFilterTest.TestController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, SecurityExceptionHandler.class,
        JwtProvider.class, JwtAuthenticationFilterTest.TestController.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0wMTIzNDU2Nzg5",
        "jwt.access-expiration-ms=1800000",
        "jwt.refresh-expiration-ms=1209600000"
})
public class JwtAuthenticationFilterTest {

    private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0wMTIzNDU2Nzg5";
    private static final String OTHER_SECRET = "YW5vdGhlci1zZWNyZXQta2V5LWZvci1mb3JnZWQtdG9rZW4tOTg3NjU0MzIxMA==";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private SocialUserService socialUserService;

    @MockitoBean
    private SocialLoginHandler socialLoginHandler;

    @Test
    @DisplayName("토큰이 없으면 401")
    void noToken_returns401() throws Exception {
        mockMvc.perform(get("/test/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("다른 키로 서명된 위조 토큰이면 401")
    void forgedToken_returns401() throws Exception {
        // TODO: new JwtProvider(OTHER_SECRET, 1800000L)로 토큰을 만들어 Bearer 헤더로 전송
        String token = new JwtProvider(OTHER_SECRET, 1800000L, 1209600000L)
                .createAccessToken(1L, Role.USER);

        mockMvc.perform(get("/test/protected")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("유효한 토큰이면 통과(200)")
    void validToken_returns200() throws Exception {
        // TODO: jwtProvider.createAccessToken(1L, Role.USER)로 만든 토큰을 Bearer 헤더로 전송
        String token = jwtProvider.createAccessToken(1L, Role.USER);

        mockMvc.perform(get("/test/protected")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Bearer 스킴은 대소문자를 구분하지 않는다")
    void lowercaseBearer_returns200() throws Exception {
        String token = jwtProvider.createAccessToken(1L, Role.USER);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("만료된 토큰이면 401")
    void expiredToken_returns401() throws Exception {
        // TODO: new JwtProvider(SECRET, -1000L)로 이미 만료된 토큰 생성
        String token = new JwtProvider(SECRET, -1000L, 1209600000L)
                .createAccessToken(1L, Role.USER);

        mockMvc.perform(get("/test/protected")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("권한이 부족하면 403")
    void insufficientRole_returns403() throws Exception {
        // TODO: USER 토큰으로 /test/admin 호출
        String token = jwtProvider.createAccessToken(1L, Role.USER);

        mockMvc.perform(get("/test/admin")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("토큰의 회원 ID와 역할이 인증 정보에 그대로 담긴다")
    void validToken_setsPrincipalAndRole() throws Exception {
        String token = jwtProvider.createAccessToken(42L, Role.USER);

        mockMvc.perform(get("/test/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("42:[ROLE_USER]"));
    }

    @Test
    @DisplayName("Refresh Token으로는 인증할 수 없다(401)")
    void refreshToken_returns401() throws Exception {
        String refreshToken = jwtProvider.createRefreshToken(1L);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }


    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig { }

    @RestController
    static class TestController {

        @GetMapping("/test/protected")
        String protectedApi() {
            return "ok";
        }

        @GetMapping("/test/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String adminApi() {
            return "admin";
        }

        @GetMapping("/test/me")
        String me(Authentication authentication) {
            return authentication.getPrincipal() + ":" + authentication.getAuthorities();
        }
    }
}
