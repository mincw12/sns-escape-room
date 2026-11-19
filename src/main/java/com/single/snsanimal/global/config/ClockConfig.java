package com.single.snsanimal.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * "지금 시각"을 Bean 으로 주입받기 위한 설정.
 * 서비스에서 LocalDateTime.now() 를 직접 부르면 만료·잠금 같은 시간 로직을 테스트할 수 없어서,
 * LocalDateTime.now(clock) 으로 쓰고 테스트에서는 고정된 Clock 을 넣는다.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
