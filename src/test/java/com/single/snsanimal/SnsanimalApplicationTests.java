package com.single.snsanimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.TimeUnit;

/**
 * 앱 전체가 뜨는지 확인한다 (DB·Flyway·엔티티 검증 포함).
 * DB 접속 정보는 spring-boot-docker-compose 가 compose.yaml 을 보고 채우는데, 테스트에서는 기본으로 꺼져 있어서
 * 여기서만 켠다 (skip.in-tests=false). Docker 가 꺼져 있으면 DB 를 띄울 수 없으므로 실패 대신 건너뛴다
 * — 늘 실패하는 테스트가 있으면 진짜 실패를 놓치기 쉽다.
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "dockerRunning", disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
class SnsanimalApplicationTests {

    @Test
    void contextLoads() {
    }

    static boolean dockerRunning() {
        try {
            Process process = new ProcessBuilder("docker", "info").redirectErrorStream(true).start();
            process.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
