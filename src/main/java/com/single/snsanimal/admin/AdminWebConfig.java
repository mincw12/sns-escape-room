package com.single.snsanimal.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 관리자 API 에 비밀번호 재확인 검사를 건다 ({@link AdminReauthInterceptor}) */
@Configuration
@RequiredArgsConstructor
public class AdminWebConfig implements WebMvcConfigurer {

    private final AdminReauthInterceptor adminReauthInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminReauthInterceptor)
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns(
                        "/api/admin/reauth",                  // 확인하는 요청 자체
                        "/api/admin/members/*/sanctions",     // 서비스가 비밀번호 또는 최근 확인을 직접 검사
                        "/api/admin/members/*/withdraw",      // 요청 본문의 비밀번호로 확인
                        "/api/admin/content/*/*/export", // 요청 본문의 비밀번호로 확인 (정답이 들어 있어서 매번)
                        "/api/admin/content/*/*/check",  // 검사만: 넣어 본 뒤 되돌려서 아무것도 바뀌지 않는다
                        "/api/admin/preview/**");             // 체험: 관리자의 그림자 계정만 바뀐다 (AdminPreviewService)
    }
}
