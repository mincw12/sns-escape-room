package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.RecoveryQuestionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SignupPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // 공통 given 을 setUp 에 두고, 일부 테스트는 그중 일부만 쓴다
class AccountRecoveryServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 12, 0);
    /** 테스트를 빠르게 하려고 BCrypt 비용을 최소(4)로 둔다. 실제 비교 로직은 그대로 */
    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);

    @Mock MemberRepository memberRepository;
    @Mock MemberRecoveryRepository memberRecoveryRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;

    LoginAttemptLimiter loginAttemptLimiter;
    AccountRecoveryService service;
    Member member;
    MemberRecovery recovery;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);
        loginAttemptLimiter = new LoginAttemptLimiter(clock);
        service = new AccountRecoveryService(memberRepository, memberRecoveryRepository, refreshTokenRepository,
                loginAttemptLimiter, new SignupPolicy(), ENCODER, clock);

        member = Member.signup("rabbit01", "rabbit01@test.com", ENCODER.encode("abcd1234!"), "토끼좋아");
        ReflectionTestUtils.setField(member, "id", 1L);
        recovery = MemberRecovery.create(member, RecoveryQuestion.FIRST_PET,
                ENCODER.encode(MemberRecovery.normalizeAnswer("초코 우유")));
        ReflectionTestUtils.setField(recovery, "memberId", 1L);

        given(memberRepository.findByEmail("rabbit01@test.com")).willReturn(Optional.of(member));
        given(memberRecoveryRepository.findById(1L)).willReturn(Optional.of(recovery));
        given(memberRecoveryRepository.findForUpdate(1L)).willReturn(Optional.of(recovery));
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ---------- 비밀 질문 보기 ----------

    @Test
    void 이메일로_내_비밀_질문을_보여_준다_이메일은_정규화한다() {
        RecoveryQuestionResponse question = service.question("  Rabbit01@Test.com ", null);

        assertThat(question.getCode()).isEqualTo("FIRST_PET");
        assertThat(question.getText()).isEqualTo(RecoveryQuestion.FIRST_PET.getText());
    }

    @Test
    void 비밀번호_찾기는_아이디와_이메일이_같은_회원이어야_한다() {
        assertThat(service.question("rabbit01@test.com", "RABBIT01").getCode()).isEqualTo("FIRST_PET");
        assertError(() -> service.question("rabbit01@test.com", "other99"), ErrorCode.RECOVERY_MEMBER_NOT_FOUND);
    }

    @Test
    void 없는_이메일이면_찾을_수_없다() {
        given(memberRepository.findByEmail("nobody@test.com")).willReturn(Optional.empty());

        assertError(() -> service.question("nobody@test.com", null), ErrorCode.RECOVERY_MEMBER_NOT_FOUND);
    }

    @Test
    void 잠금_중이면_질문도_보여_주지_않는다() {
        ReflectionTestUtils.setField(recovery, "lockedUntil", NOW.plusMinutes(10));

        assertError(() -> service.question("rabbit01@test.com", null), ErrorCode.RECOVERY_LOCKED);
    }

    // ---------- 아이디 찾기 ----------

    @Test
    void 답이_맞으면_아이디를_돌려주고_실패_횟수를_지운다_띄어쓰기와_대소문자는_무시() {
        ReflectionTestUtils.setField(recovery, "failedCount", 3);

        assertThat(service.findLoginId("rabbit01@test.com", "초코우유 ")).isEqualTo("rabbit01");
        assertThat(recovery.getFailedCount()).isZero();
    }

    @Test
    void 답이_틀리면_횟수를_쌓고_5번째에_30분_잠근다() {
        for (int i = 1; i <= 4; i++) {
            assertError(() -> service.findLoginId("rabbit01@test.com", "바닐라"), ErrorCode.RECOVERY_ANSWER_MISMATCH);
            assertThat(recovery.getFailedCount()).isEqualTo(i);
        }
        assertError(() -> service.findLoginId("rabbit01@test.com", "바닐라"), ErrorCode.RECOVERY_LOCKED);
        assertThat(recovery.getLockedUntil()).isEqualTo(NOW.plusMinutes(30));

        // 잠긴 동안에는 맞는 답도 받지 않는다
        assertError(() -> service.findLoginId("rabbit01@test.com", "초코우유"), ErrorCode.RECOVERY_LOCKED);
    }

    @Test
    void 잠금이_끝나면_다시_답할_수_있다() {
        ReflectionTestUtils.setField(recovery, "lockedUntil", NOW.minusSeconds(1));

        assertThat(service.findLoginId("rabbit01@test.com", "초코우유")).isEqualTo("rabbit01");
        assertThat(recovery.getLockedUntil()).isNull();
    }

    // ---------- 비밀번호 재설정 ----------

    @Test
    void 답이_맞으면_비밀번호를_바꾸고_모든_기기에서_로그아웃시키고_로그인_실패_횟수를_지운다() {
        String idKey = LoginAttemptLimiter.loginIdKey("rabbit01");
        for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES_PER_LOGIN_ID; i++) {
            loginAttemptLimiter.recordFailure(idKey);
        }

        service.resetPassword("rabbit01", "rabbit01@test.com", "초코우유", "efgh5678!", "efgh5678!");

        assertThat(ENCODER.matches("efgh5678!", member.getPassword())).isTrue();
        verify(refreshTokenRepository).deleteAllByMemberId(1L);
        loginAttemptLimiter.assertAllowed(idKey, LoginAttemptLimiter.MAX_FAILURES_PER_LOGIN_ID); // 막히지 않음
    }

    @Test
    void 답이_틀리면_비밀번호를_바꾸지_않는다() {
        String before = member.getPassword();

        assertError(() -> service.resetPassword("rabbit01", "rabbit01@test.com", "바닐라", "efgh5678!", "efgh5678!"),
                ErrorCode.RECOVERY_ANSWER_MISMATCH);
        assertThat(member.getPassword()).isEqualTo(before);
        verify(refreshTokenRepository, never()).deleteAllByMemberId(any());
    }

    @Test
    void 새_비밀번호_규칙이_틀리면_답_기회를_쓰지_않는다() {
        assertError(() -> service.resetPassword("rabbit01", "rabbit01@test.com", "바닐라", "efgh5678!", "다른값1!"),
                ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        assertError(() -> service.resetPassword("rabbit01", "rabbit01@test.com", "바닐라", "Rabbit01!x", "Rabbit01!x"),
                ErrorCode.PASSWORD_CONTAINS_LOGIN_ID);
        assertThat(recovery.getFailedCount()).isZero();
        verify(memberRecoveryRepository, never()).findForUpdate(any());
    }

    @Test
    void 아이디가_이메일과_다른_회원이면_바꾸지_않는다() {
        assertError(() -> service.resetPassword("other99", "rabbit01@test.com", "초코우유", "efgh5678!", "efgh5678!"),
                ErrorCode.RECOVERY_MEMBER_NOT_FOUND);
        verify(memberRecoveryRepository, never()).findForUpdate(any());
    }
}
