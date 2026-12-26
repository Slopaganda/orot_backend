package com.slop.orot.global.config;

import com.slop.orot.domain.auth.support.SocialLoginHandler;
import com.slop.orot.domain.auth.support.SocialUserService;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import com.slop.orot.global.jwt.JwtAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final SecurityExceptionHandler securityExceptionHandler;

    /**
     * 비밀번호 암호화 도구
     * 가입할 때 비밀번호를 BCrypt 해시로 바꾸고, 로그인할 때 입력값이 해시와 맞는지 비교한다.
     * 해시는 원래 값으로 되돌릴 수 없어, DB가 유출돼도 비밀번호가 바로 드러나지 않는다.
     *
     * @return BCrypt 방식의 비밀번호 인코더
     * */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 보안 규칙 설정
     * 요청이 컨트롤러에 도착하기 전에 거치는 검문소로, 아래 규칙을 적용한다.
     *
     * - CORS: corsConfigurationSource Bean의 규칙을 사용
     * - CSRF: Access Token을 Authorization 헤더로 받으므로 끔
     * - 세션: 로그인 상태를 서버 세션에 저장하지 않음(STATELESS)
     * - 예외: 인증 실패(401)와 권한 부족(403) 응답은 SecurityExceptionHandler가 처리
     * - 권한: 로그아웃을 제외한 /api/auth/**는 누구나, 나머지는 로그인한 회원만 접근
     * - 소셜 로그인: 시작과 콜백 주소만 Spring Security가 처리하고, 결과는 SocialLoginHandler가 토큰으로 바꿈
     * - JWT 필터: 요청의 Access Token을 확인해 인증 정보를 등록
     *
     * @param http 보안 규칙을 조립하는 객체
     * @param socialUserService 소셜 서비스에서 사용자 정보를 가져오는 서비스
     * @param socialLoginHandler 소셜 로그인 성공·실패를 처리하는 핸들러
     * @return 완성된 보안 필터 체인
     * */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SocialUserService socialUserService,
                                                   SocialLoginHandler socialLoginHandler) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exception -> exception.authenticationEntryPoint(securityExceptionHandler).accessDeniedHandler(securityExceptionHandler))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // 로그아웃은 접속이 되야 로그아웃 가능
                        .requestMatchers("/api/auth/logout").authenticated()
                        // 전체 허용
                        .requestMatchers("/api/auth/**").permitAll()
                        // ALB 헬스 체크는 토큰 없이 부른다
                        .requestMatchers("/actuator/health").permitAll()
                        // S3 적용 전까지는 서버가 기업 이미지를 내려준다. <img> 요청에는 토큰이 없어 보기(GET)만 연다
                        .requestMatchers(HttpMethod.GET, "/api/company-images/**").permitAll()
                        // ADMIN ROLE만 허용
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // 참여자 메인과 실무 문제 목록은 로그인 없이 볼 수 있다
                        .requestMatchers(HttpMethod.GET, "/api/problems/user").permitAll()
                        // USER ROLE만 허용
                        .requestMatchers("/api/problems/user/**").hasRole("USER")
                        .requestMatchers("/api/submissions/**", "/api/privacy-checks/**").hasRole("USER")
                        .requestMatchers("/api/practice/**", "/api/users/**").hasRole("USER")
                        .requestMatchers("/api/chatbot/**").hasRole("USER")
                        // COMPANY ROLE만 허용
                        .requestMatchers("/api/problems/**").hasRole("COMPANY")
                        .requestMatchers("/api/companies/**").hasRole("COMPANY")
                        .requestMatchers("/api/answer-reviews/**").hasRole("COMPANY")
                        .anyRequest().authenticated())
                // 배포 서버는 /api/로 시작하는 주소만 백엔드로 보내므로 기본 주소 대신 /api 아래를 쓴다
                .oauth2Login(oauth2 -> oauth2
                        .authorizationEndpoint(endpoint -> endpoint.baseUri("/api/auth/oauth2/authorize"))
                        .redirectionEndpoint(endpoint -> endpoint.baseUri("/api/auth/oauth2/callback/*"))
                        .userInfoEndpoint(endpoint -> endpoint.userService(socialUserService))
                        // 소셜 Access Token은 로그인 뒤에 쓰지 않는다. 세션에만 두고 세션과 함께 버린다
                        .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                        .successHandler(socialLoginHandler)
                        .failureHandler(socialLoginHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS 허용 규칙
     * 브라우저는 다른 출처(프로토콜, 주소, 포트 중 하나라도 다른 곳)의 응답을 기본으로 차단한다.
     * 프론트 서버가 /api/** 를 호출할 수 있도록 허용할 출처, 메서드, 헤더를 정한다.
     * allowCredentials(true)는 Refresh Token 쿠키를 주고받기 위해 필요하다.
     *
     * @param allowedOrigins 허용할 프론트 주소 목록 (application.properties의 cors.allowed-origins)
     * @return /api/** 경로에 적용할 CORS 규칙
     * */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));

        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        // 첨부 다운로드 때 프론트가 파일 이름을 읽을 수 있게 한다.
        // Date는 풀이 화면 타이머가 서버 시각과 브라우저 시각의 차이를 계산할 때 읽는다.
        configuration.setExposedHeaders(List.of("Content-Disposition", "Date"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);

        return source;
    }
}
