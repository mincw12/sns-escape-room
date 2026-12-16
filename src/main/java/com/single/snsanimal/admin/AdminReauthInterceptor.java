package com.single.snsanimal.admin;

import com.single.snsanimal.global.security.AuthMember;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * 바꾸는 관리자 요청(GET·HEAD·OPTIONS 가 아닌 /api/admin/**)은 최근 10분 안에 비밀번호를 다시 확인했어야 한다 ({@link AdminReauth}).
 * API 마다 검사를 붙이지 않고 한 곳에서 거는 이유: 나중에 관리자 API 를 새로 만들어도 빠뜨릴 수 없다 (기본이 막힘).
 * 예외 (AdminWebConfig 에서 경로로 뺀다):
 * - /api/admin/reauth : 확인하는 요청 자체
 * - 제재 · 강제 탈퇴 : 요청 본문으로 비밀번호를 받거나 서비스가 직접 확인한다 (AdminMemberService)
 * - /api/admin/preview/** : 관리자 체험. 그림자 계정의 진행만 바뀐다 (AdminPreviewService)
 * 관리자 권한 자체는 그보다 먼저 SecurityConfig 가 검사한다.
 */
@Component
@RequiredArgsConstructor
public class AdminReauthInterceptor implements HandlerInterceptor {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final AdminReauth adminReauth;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (READ_METHODS.contains(request.getMethod())) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthMember me)) {
            return true; // 로그인 검사는 SecurityConfig 가 이미 했다 (여기 올 수 없음)
        }
        adminReauth.assertConfirmed(me.memberId()); // 안 됐으면 ADMIN_014 → 공통 에러 응답
        return true;
    }
}
