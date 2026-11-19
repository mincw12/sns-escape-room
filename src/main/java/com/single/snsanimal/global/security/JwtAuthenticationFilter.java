package com.single.snsanimal.global.security;

import com.single.snsanimal.global.error.BusinessException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 요청마다 한 번: Authorization: Bearer {토큰} 이 있으면 검증해서 로그인 상태로 만든다.
 *
 * 토큰이 잘못돼도 여기서 바로 401 을 보내지 않는다. 에러 코드만 요청에 기록하고 그냥 통과시킨다.
 * - 로그인이 필요 없는 주소(회원가입 등)는 토큰이 이상해도 정상 동작해야 하고,
 * - 로그인이 필요한 주소면 SecurityErrorHandlers 가 기록된 코드(만료/위조)로 401 을 응답한다.
 * (Bean 으로 등록하지 않는다: 등록하면 Spring Boot 가 일반 서블릿 필터로도 한 번 더 걸어버림. SecurityConfig 에서 직접 생성)
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** SecurityErrorHandlers 가 읽는 요청 속성 이름 */
    public static final String AUTH_ERROR_ATTRIBUTE = "snsanimal.authError";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                AuthMember authMember = jwtProvider.parse(header.substring(BEARER_PREFIX.length()).trim());
                var authentication = new UsernamePasswordAuthenticationToken(authMember, null, authMember.authorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BusinessException e) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, e.getErrorCode());
            }
        }
        chain.doFilter(request, response);
    }
}
