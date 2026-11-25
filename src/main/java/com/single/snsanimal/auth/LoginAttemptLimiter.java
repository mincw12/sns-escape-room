package com.single.snsanimal.auth;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 비밀번호 대입 공격을 늦추는 실패 횟수 제한 (PLAN.md 4장 관리자 페이지 보안).
 * 키마다 "첫 실패부터 15분" 구간에서 실패를 세고, 한도를 넘으면 그 구간이 끝날 때까지 막는다.
 * - 로그인 아이디: 5번 — 아이디가 있든 없든 똑같이 센다 (막힘 여부로 아이디 존재가 드러나지 않게)
 * - 접속 IP: 20번 — 여러 아이디를 돌아가며 대입하는 것을 막는다
 * - 관리자 비밀번호 재확인: 5번 — 토큰만 훔친 사람이 위험한 작업을 하려고 비밀번호를 대입하는 것을 막는다
 *
 * 서버 메모리에 둔다: 서버가 한 대라 충분하고, 재시작하면 초기화된다 (그 사이 공격은 다시 15분 구간을 밟아야 한다).
 * 서버를 여러 대로 늘리면 Redis 같은 공유 저장소로 옮겨야 한다.
 */
@Component
public class LoginAttemptLimiter {

    public static final int MAX_FAILURES_PER_LOGIN_ID = 5;
    public static final int MAX_FAILURES_PER_IP = 20;
    public static final int MAX_FAILURES_PER_REAUTH = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    /** 기록이 이만큼 쌓이면 끝난 구간을 지운다 (메모리가 계속 늘지 않게) */
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    private record Failures(int count, LocalDateTime windowStart) {
        boolean expired(LocalDateTime now) {
            return !now.isBefore(windowStart.plus(WINDOW));
        }
    }

    public static String loginIdKey(String normalizedLoginId) {
        return "id:" + normalizedLoginId;
    }

    public static String ipKey(String ip) {
        return "ip:" + ip;
    }

    public static String reauthKey(Long adminId) {
        return "reauth:" + adminId;
    }

    /** 이 키가 한도까지 실패했으면 LOGIN_TOO_MANY_ATTEMPTS. key 가 null 이면 (IP 를 모를 때) 건너뛴다 */
    public void assertAllowed(String key, int max) {
        if (key == null) {
            return;
        }
        Failures f = failures.get(key);
        if (f != null && !f.expired(now()) && f.count() >= max) {
            throw new BusinessException(ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
        }
    }

    public void recordFailure(String key) {
        if (key == null) {
            return;
        }
        LocalDateTime now = now();
        failures.merge(key, new Failures(1, now),
                (old, one) -> old.expired(now) ? one : new Failures(old.count() + 1, old.windowStart()));
        if (failures.size() > CLEANUP_THRESHOLD) {
            failures.values().removeIf(f -> f.expired(now));
        }
    }

    /** 성공하면 그 키의 실패를 지운다 (IP 는 지우지 않는다: 한 아이디로 성공해도 다른 아이디 대입은 계속 센다) */
    public void reset(String key) {
        if (key != null) {
            failures.remove(key);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
