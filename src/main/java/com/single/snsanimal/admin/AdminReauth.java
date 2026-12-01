package com.single.snsanimal.admin;

import com.single.snsanimal.auth.LoginAttemptLimiter;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 관리자 비밀번호 다시 확인 ("sudo 모드").
 * 바꾸는 관리자 작업(제재·해제·삭제·방 콘텐츠 등록)은 최근 10분 안에 비밀번호를 다시 확인한 관리자만 할 수 있다.
 * 자리를 비운 관리자 PC 나 훔친 Access 토큰만으로는 바꾸는 작업을 할 수 없게 한다.
 * 한 번 확인하면 10분 동안 유지해서, 콘텐츠를 여러 번 넣을 때 매번 묻지 않는다.
 *
 * - 확인: POST /api/admin/reauth, 또는 비밀번호를 함께 받는 작업(계정 정지·영구 제재·강제 탈퇴)이 성공했을 때
 * - 검사: {@link AdminReauthInterceptor} 가 GET 이 아닌 /api/admin/** 요청마다
 * - 15분에 5번 틀리면 잠시 막는다 (비밀번호 대입 방지, LoginAttemptLimiter)
 * - 메모리에만 둔다: 서버를 다시 켜면 다시 확인해야 한다 (더 안전한 쪽)
 */
@Component
@RequiredArgsConstructor
public class AdminReauth {

    public static final Duration WINDOW = Duration.ofMinutes(10);

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter attemptLimiter;
    private final Clock clock;
    /** 관리자 id → 확인이 유지되는 마지막 시각 */
    private final Map<Long, Instant> confirmedUntil = new ConcurrentHashMap<>();

    /**
     * 비밀번호를 확인하고, 맞으면 10분 동안 확인된 상태로 둔다. 확인이 끝나는 시각을 돌려준다.
     * @throws BusinessException PASSWORD_MISMATCH 틀림 / LOGIN_TOO_MANY_ATTEMPTS 15분에 5번 틀림
     */
    public Instant confirm(Long adminId, String rawPassword) {
        String key = LoginAttemptLimiter.reauthKey(adminId);
        attemptLimiter.assertAllowed(key, LoginAttemptLimiter.MAX_FAILURES_PER_REAUTH);
        String hash = memberRepository.findById(adminId).map(m -> m.getPassword()).orElse(null);
        if (rawPassword == null || rawPassword.isEmpty() || hash == null || !passwordEncoder.matches(rawPassword, hash)) {
            attemptLimiter.recordFailure(key);
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
        attemptLimiter.reset(key);
        Instant until = clock.instant().plus(WINDOW);
        confirmedUntil.put(adminId, until);
        return until;
    }

    /** 최근 10분 안에 확인했는지 */
    public boolean isConfirmed(Long adminId) {
        Instant until = confirmedUntil.get(adminId);
        if (until == null) {
            return false;
        }
        if (!clock.instant().isBefore(until)) {
            confirmedUntil.remove(adminId, until);
            return false;
        }
        return true;
    }

    /** @throws BusinessException ADMIN_REAUTH_REQUIRED 확인한 지 10분이 지났거나 확인한 적이 없음 */
    public void assertConfirmed(Long adminId) {
        if (!isConfirmed(adminId)) {
            throw new BusinessException(ErrorCode.ADMIN_REAUTH_REQUIRED);
        }
    }
}
