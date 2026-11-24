package com.single.snsanimal.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * created_at · updated_at 자동 기록.
 * 기본값은 서버 시스템 시간대(LocalDateTime.now())라서, 서비스가 쓰는 Clock(서울)과 어긋날 수 있다.
 * (예: AWS 서버가 UTC 면 정답 시도 구간 시작은 서울 시각, 제출 기록은 UTC 시각 → 구간 안 횟수를 잘못 센다)
 * 그래서 같은 Clock 으로 기록하게 한다.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaConfig {

    @Bean
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
