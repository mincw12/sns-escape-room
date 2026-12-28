package com.single.snsanimal.global.config;

import com.single.snsanimal.global.security.ActiveAdminAuthorizationManager;
import com.single.snsanimal.global.security.JwtAuthenticationFilter;
import com.single.snsanimal.global.security.JwtProperties;
import com.single.snsanimal.global.security.JwtProvider;
import com.single.snsanimal.global.security.SecurityErrorHandlers;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    /** 로그인 없이 호출 가능한 API */
    private static final String[] PUBLIC_API = {
            "/api/auth/signup",
            "/api/auth/login",
            "/api/auth/reissue",          // Refresh 쿠키로 인증
            "/api/auth/logout",           // Refresh 쿠키로 인증 (Access 가 만료돼도 로그아웃 가능해야 함)
            "/api/auth/email-verifications/**",
            "/api/auth/recovery-questions",
            "/api/auth/recovery/**",      // 아이디·비밀번호 찾기 (비밀 질문의 답으로 본인 확인)
            "/api/members/check-login-id",
            "/api/members/check-email",
            "/api/members/check-nickname",
            "/api/escape/themes/*/cover", // 테마 표지 그림 (<img> 로 받는다, 숨긴 테마는 없는 그림처럼)
    };

    /**
     * 화면에 거는 Content-Security-Policy. 스크립트·연결·폼은 이 사이트로만, 다른 사이트 안에 넣는 것(frame)은 금지.
     * style 의 'unsafe-inline' 은 브라우저 기본 다이얼로그·JS 가 바꾸는 style 속성용 (스크립트 실행 위험은 없다)
     */
    static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data: blob:", // blob: 방 이미지 (토큰을 붙여 fetch 로 받아 보여 준다)
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtProvider jwtProvider,
                                           SecurityErrorHandlers errorHandlers,
                                           ActiveAdminAuthorizationManager activeAdmin) throws Exception {
        http
                // JWT 헤더 방식이라 세션·폼 로그인·Spring 기본 로그아웃을 쓰지 않는다.
                // CSRF: Access 토큰은 헤더로 보내므로 해당 없음. 쿠키를 쓰는 reissue/logout 은
                //       SameSite=Strict 쿠키라 다른 사이트에서 보낸 요청에는 쿠키가 실리지 않는다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 보안 헤더 (기본으로 붙는 X-Content-Type-Options, X-Frame-Options: DENY, Cache-Control 에 더해)
                // CSP: 이 사이트의 파일(script-src 'self')만 실행한다 → 어딘가에 XSS 가 생겨도 심은 스크립트·외부 스크립트가
                //      실행되지 않아, 메모리에 있는 관리자 토큰으로 관리자 API 를 부르지 못한다.
                //      화면은 인라인 스크립트를 쓰지 않는다. Swagger UI 는 자체 인라인 코드가 있어서 CSP 에서 뺀다 (운영에서는 꺼 둔다)
                .headers(headers -> headers
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                new NegatedRequestMatcher(new OrRequestMatcher(
                                        PathPatternRequestMatcher.withDefaults().matcher("/swagger-ui/**"),
                                        PathPatternRequestMatcher.withDefaults().matcher("/v3/api-docs/**"))),
                                new ContentSecurityPolicyHeaderWriter(CONTENT_SECURITY_POLICY)))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errorHandlers)
                        .accessDeniedHandler(errorHandlers))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_API).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        // 관리자 API: 토큰이 관리자·ACTIVE 이고, DB 에서도 지금 ACTIVE 인 관리자여야 한다.
                        // 토큰만 믿으면 관리자 해제·탈퇴 뒤에도 남은 Access 토큰(최대 30분)으로 관리자 API 를 쓸 수 있다
                        .requestMatchers("/actuator/**", "/api/admin/**", "/api/dev/**").access(AuthorizationManagers.allOf(
                                AuthorityAuthorizationManager.hasRole("ADMIN"),
                                AuthorityAuthorizationManager.hasAuthority("STATUS_ACTIVE"),
                                activeAdmin))
                        // 그 밖의 API 는 ACTIVE 회원만. 탈퇴 직후 아직 만료되지 않은 Access 토큰(STATUS_WITHDRAWN)도 여기서 막힌다
                        .requestMatchers("/api/**").hasAuthority("STATUS_ACTIVE")
                        // 화면(HTML)·정적 파일·Swagger 는 누구나. 화면 안의 데이터는 위 API 규칙으로 보호된다.
                        .anyRequest().permitAll());
        return http.build();
    }
}
