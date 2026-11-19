package com.single.snsanimal.auth;

import com.single.snsanimal.member.MemberStatus;

/**
 * 로그인·재발급 결과 (서비스 → 컨트롤러 내부 전달용).
 * refreshToken 원문은 응답 본문에 넣지 않고 컨트롤러가 HttpOnly 쿠키로만 내려준다.
 */
public record AuthTokens(
        String accessToken,
        long accessTokenExpiresIn,
        String refreshToken,
        long refreshTokenMaxAge,
        MemberStatus status,
        String nickname
) {
}
