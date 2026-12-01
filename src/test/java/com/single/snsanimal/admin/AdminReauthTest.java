package com.single.snsanimal.admin;

import com.single.snsanimal.auth.LoginAttemptLimiter;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class AdminReauthTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);

    @Mock MemberRepository memberRepository;

    /** 테스트가 시간을 앞으로 돌릴 수 있는 시계 */
    static class MovableClock extends Clock {
        Instant now = Instant.parse("2026-12-01T03:00:00Z");

        @Override public ZoneId getZone() { return SEOUL; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }

        void advance(Duration d) { now = now.plus(d); }
    }

    MovableClock clock;
    AdminReauth reauth;

    @BeforeEach
    void setUp() {
        clock = new MovableClock();
        reauth = new AdminReauth(memberRepository, ENCODER, new LoginAttemptLimiter(clock), clock);
        Member admin = Member.signup("ad123", "ad@test.com", ENCODER.encode("admin-pw"), "관리자");
        given(memberRepository.findById(1L)).willReturn(Optional.of(admin));
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 비밀번호가_맞으면_10분_동안_확인된_상태() {
        assertThat(reauth.isConfirmed(1L)).isFalse();

        Instant until = reauth.confirm(1L, "admin-pw");

        assertThat(until).isEqualTo(clock.now.plus(AdminReauth.WINDOW));
        clock.advance(Duration.ofMinutes(9));
        assertThat(reauth.isConfirmed(1L)).isTrue();
        clock.advance(Duration.ofMinutes(1));
        assertThat(reauth.isConfirmed(1L)).isFalse();
        assertError(() -> reauth.assertConfirmed(1L), ErrorCode.ADMIN_REAUTH_REQUIRED);
    }

    @Test
    void 틀리면_확인되지_않고_5번_틀리면_맞는_비밀번호도_막는다() {
        for (int i = 0; i < 5; i++) {
            assertError(() -> reauth.confirm(1L, "wrong"), ErrorCode.PASSWORD_MISMATCH);
        }
        assertError(() -> reauth.confirm(1L, "admin-pw"), ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
        assertThat(reauth.isConfirmed(1L)).isFalse();
    }

    @Test
    void 다른_관리자의_확인은_나에게_해당하지_않는다() {
        reauth.confirm(1L, "admin-pw");

        assertThat(reauth.isConfirmed(2L)).isFalse();
    }
}
