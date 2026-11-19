package com.single.snsanimal.global.security;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.MemberStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Security 단계에서 막힌 요청(401·403)도 컨트롤러 에러와 똑같이 { code, message } 로 응답하기 위한 연결부.
 * 직접 JSON 을 쓰지 않고 BusinessException 을 GlobalExceptionHandler 로 넘겨서 응답 형식을 한 곳에서 관리한다.
 */
@Component
public class SecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final HandlerExceptionResolver resolver;

    public SecurityErrorHandlers(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    /** 401: 로그인이 필요한데 토큰이 없거나(AUTH_004), 만료(AUTH_002)·위조(AUTH_003) */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e) {
        Object recorded = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE);
        ErrorCode code = recorded instanceof ErrorCode errorCode ? errorCode : ErrorCode.LOGIN_REQUIRED;
        resolver.resolveException(request, response, null, new BusinessException(code));
    }

    /**
     * 403: 로그인은 했지만 권한 부족.
     * 성향 테스트 전(ONBOARDING)이라 막힌 경우만 ANIMAL_001 (테스트를 하면 풀린다).
     * 관리자 API 는 테스트를 해도 열리지 않으므로 ONBOARDING 이어도 AUTH_006.
     */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean onboarding = authentication != null
                && authentication.getPrincipal() instanceof AuthMember member
                && member.status() == MemberStatus.ONBOARDING;
        boolean adminApi = request.getRequestURI().startsWith(request.getContextPath() + "/api/admin/")
                || request.getRequestURI().startsWith(request.getContextPath() + "/actuator/");
        ErrorCode code = onboarding && !adminApi ? ErrorCode.ANIMAL_TEST_REQUIRED : ErrorCode.ACCESS_DENIED;
        resolver.resolveException(request, response, null, new BusinessException(code));
    }
}
