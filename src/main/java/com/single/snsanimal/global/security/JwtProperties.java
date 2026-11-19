package com.single.snsanimal.global.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * application.properties 의 app.jwt.* 값.
 * (record + @ConfigurationProperties: 설정값을 타입이 있는 객체로 받는 방법. SecurityConfig 에서 활성화)
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        String secret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        boolean cookieSecure
) {
    public JwtProperties {
        // HS256 은 키가 256비트(32바이트) 이상이어야 안전하다. 짧으면 앱이 아예 뜨지 않게 막는다.
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret 은 32바이트 이상이어야 합니다.");
        }
    }

    public byte[] secretBytes() {
        return secret.getBytes(StandardCharsets.UTF_8);
    }
}
