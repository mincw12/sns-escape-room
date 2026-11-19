package com.single.snsanimal.global.config;

import com.single.snsanimal.global.security.JwtAuthenticationFilter;
import com.single.snsanimal.global.security.JwtProperties;
import com.single.snsanimal.global.security.JwtProvider;
import com.single.snsanimal.global.security.SecurityErrorHandlers;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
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
            "/api/members/check-login-id",
            "/api/members/check-email",
            "/api/members/check-nickname",
    };

    /** 성향 테스트 전(ONBOARDING)에도 호출 가능한 API. 그 밖의 /api/** 는 ACTIVE 만 */
    private static final String[] ONBOARDING_ALLOWED_API = {
            "/api/members/me",
            "/api/members/me/withdraw",
            "/api/onboarding/**",
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtProvider jwtProvider,
                                           SecurityErrorHandlers errorHandlers) throws Exception {
        http
                // JWT 헤더 방식이라 세션·폼 로그인·Spring 기본 로그아웃을 쓰지 않는다.
                // CSRF: Access 토큰은 헤더로 보내므로 해당 없음. 쿠키를 쓰는 reissue/logout 은
                //       SameSite=Strict 쿠키라 다른 사이트에서 보낸 요청에는 쿠키가 실리지 않는다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errorHandlers)
                        .accessDeniedHandler(errorHandlers))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_API).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/actuator/**", "/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(ONBOARDING_ALLOWED_API).authenticated()
                        .requestMatchers("/api/**").hasAuthority("STATUS_ACTIVE")
                        // 화면(HTML)·정적 파일·Swagger 는 누구나. 화면 안의 데이터는 위 API 규칙으로 보호된다.
                        .anyRequest().permitAll());
        return http.build();
    }
}
