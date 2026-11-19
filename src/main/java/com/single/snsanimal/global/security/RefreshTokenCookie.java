package com.single.snsanimal.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Refresh 토큰 쿠키 생성.
 * - HttpOnly: JavaScript 가 읽을 수 없음 → 화면에 XSS 가 생겨도 토큰을 훔쳐갈 수 없다
 * - Secure: HTTPS 로만 전송 (localhost 는 브라우저가 예외로 허용)
 * - SameSite=Strict: 다른 사이트에서 보낸 요청에는 실리지 않음 → CSRF 방어
 * - Path=/api/auth: 재발급·로그아웃 요청에만 실림 (다른 API 요청마다 불필요하게 보내지 않음)
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookie {

    public static final String NAME = "refresh_token";
    private static final String PATH = "/api/auth";

    private final JwtProperties properties;

    public ResponseCookie create(String refreshToken, long maxAgeSeconds) {
        return base(refreshToken).maxAge(Duration.ofSeconds(maxAgeSeconds)).build();
    }

    /** 로그아웃·재발급 실패 시 쿠키 삭제 (같은 이름·경로로 maxAge 0) */
    public ResponseCookie expire() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path(PATH);
    }
}
