package com.single.snsanimal.auth;

import com.single.snsanimal.member.MemberSanctionRepository;
import com.single.snsanimal.member.SanctionPolicy;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.JwtProperties;
import com.single.snsanimal.global.security.JwtProvider;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import com.single.snsanimal.member.SignupPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 12, 0);
    private static final JwtProperties PROPS = new JwtProperties(
            "test-secret-key-that-is-at-least-32-bytes-long", Duration.ofMinutes(30), Duration.ofDays(14), true);
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);

    @Mock MemberRepository memberRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock MemberSanctionRepository memberSanctionRepository;

    AuthService authService;
    Member member;

    @BeforeEach
    void setUp() {
        given(passwordEncoder.encode(anyString())).willReturn("dummy-hash");
        authService = new AuthService(memberRepository, refreshTokenRepository, passwordEncoder,
                new SignupPolicy(), new JwtProvider(PROPS, CLOCK), PROPS,
                new SanctionPolicy(memberSanctionRepository, CLOCK), new LoginAttemptLimiter(CLOCK), CLOCK);

        member = Member.signup("rabbit01", "rabbit01@test.com", "stored-hash", "토끼좋아");
        ReflectionTestUtils.setField(member, "id", 1L);
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ---------- 로그인 ----------

    @Test
    void 로그인_성공시_Access와_Refresh를_발급하고_DB에는_Refresh_해시만_저장한다() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("abcd1234!", "stored-hash")).willReturn(true);

        AuthTokens tokens = authService.login(" Rabbit01 ", "abcd1234!", "10.0.0.1");

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(AuthService.sha256(tokens.refreshToken()))
                .isNotEqualTo(tokens.refreshToken());
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plusDays(14));
        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.accessTokenExpiresIn()).isEqualTo(1800);
        assertThat(tokens.status()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void 로그인하면_마지막_로그인_시각을_남긴다() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("abcd1234!", "stored-hash")).willReturn(true);

        authService.login("rabbit01", "abcd1234!", "10.0.0.1");

        assertThat(member.getLastLoginAt()).isEqualTo(NOW);
    }

    @Test
    void 계정_정지면_비밀번호가_맞아도_토큰을_주지_않는다() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("abcd1234!", "stored-hash")).willReturn(true);
        given(memberSanctionRepository.existsActive(any(), any(), any())).willReturn(true);

        assertError(() -> authService.login("rabbit01", "abcd1234!", "10.0.0.1"), ErrorCode.ACCOUNT_SUSPENDED);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 비밀번호가_틀리면_정지_여부를_알리지_않고_AUTH_001() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "stored-hash")).willReturn(false);

        assertError(() -> authService.login("rabbit01", "wrong", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
        verify(memberSanctionRepository, never()).existsActive(any(), any(), any());
    }

    @Test
    void 비밀번호가_틀리면_AUTH_001() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "stored-hash")).willReturn(false);

        assertError(() -> authService.login("rabbit01", "wrong", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 없는_아이디도_같은_AUTH_001이고_비밀번호_비교는_똑같이_한_번_한다() {
        given(memberRepository.findByLoginId("nobody")).willReturn(Optional.empty());

        assertError(() -> authService.login("nobody", "abcd1234!", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
        // 응답 시간으로 아이디 존재 여부가 드러나지 않도록 가짜 해시와 비교
        verify(passwordEncoder).matches("abcd1234!", "dummy-hash");
    }

    @Test
    void 탈퇴_회원은_비밀번호가_없으므로_AUTH_001() {
        ReflectionTestUtils.setField(member, "password", null);
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));

        assertError(() -> authService.login("rabbit01", "abcd1234!", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
    }

    // ---------- 로그인 시도 제한 ----------

    @Test
    void 같은_아이디로_5번_틀리면_맞는_비밀번호도_15분간_AUTH_008() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "stored-hash")).willReturn(false);
        for (int i = 0; i < 5; i++) {
            String ip = "10.0.0." + i;
            assertError(() -> authService.login("rabbit01", "wrong", ip), ErrorCode.LOGIN_FAILED);
        }

        // 대소문자·공백을 바꿔도 같은 아이디로 센다
        assertError(() -> authService.login(" RABBIT01 ", "abcd1234!", "10.0.0.9"), ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 없는_아이디도_똑같이_막혀서_아이디_존재_여부가_드러나지_않는다() {
        given(memberRepository.findByLoginId("nobody")).willReturn(Optional.empty());
        for (int i = 0; i < 5; i++) {
            String ip = "10.0.0." + i;
            assertError(() -> authService.login("nobody", "x", ip), ErrorCode.LOGIN_FAILED);
        }

        assertError(() -> authService.login("nobody", "x", "10.0.0.9"), ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
    }

    @Test
    void 로그인에_성공하면_아이디_실패_횟수를_지운다() {
        given(memberRepository.findByLoginId("rabbit01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "stored-hash")).willReturn(false);
        given(passwordEncoder.matches("abcd1234!", "stored-hash")).willReturn(true);
        for (int i = 0; i < 4; i++) {
            assertError(() -> authService.login("rabbit01", "wrong", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
        }
        authService.login("rabbit01", "abcd1234!", "10.0.0.1");

        // 다시 4번 틀려도 아직 막히지 않는다
        for (int i = 0; i < 4; i++) {
            assertError(() -> authService.login("rabbit01", "wrong", "10.0.0.1"), ErrorCode.LOGIN_FAILED);
        }
    }

    @Test
    void 한_IP에서_여러_아이디로_20번_틀리면_그_IP를_막는다() {
        given(memberRepository.findByLoginId(anyString())).willReturn(Optional.empty());
        for (int i = 0; i < 20; i++) {
            String id = "user" + i;
            assertError(() -> authService.login(id, "x", "6.6.6.6"), ErrorCode.LOGIN_FAILED);
        }

        assertError(() -> authService.login("fresh", "x", "6.6.6.6"), ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
        assertError(() -> authService.login("fresh", "x", "7.7.7.7"), ErrorCode.LOGIN_FAILED); // 다른 IP는 그대로
    }

    // ---------- 재발급 ----------

    private void givenStoredRefresh(String raw, LocalDateTime expiresAt) {
        String hash = AuthService.sha256(raw);
        given(refreshTokenRepository.findByTokenHash(hash))
                .willReturn(Optional.of(RefreshToken.issue(member, hash, expiresAt)));
    }

    @Test
    void 재발급하면_기존_Refresh는_지우고_새_Refresh를_저장한다() {
        givenStoredRefresh("old-token", NOW.plusDays(3));
        given(refreshTokenRepository.deleteByTokenHash(AuthService.sha256("old-token"))).willReturn(1);

        AuthTokens tokens = authService.reissue("old-token");

        assertThat(tokens.refreshToken()).isNotEqualTo("old-token");
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void 재발급하면_DB의_최신_권한이_새_Access_토큰에_담긴다() {
        ReflectionTestUtils.setField(member, "role", MemberRole.ADMIN); // 로그인 이후 관리자로 지정됨
        givenStoredRefresh("old-token", NOW.plusDays(3));
        given(refreshTokenRepository.deleteByTokenHash(anyString())).willReturn(1);

        AuthTokens tokens = authService.reissue("old-token");

        assertThat(new JwtProvider(PROPS, CLOCK).parse(tokens.accessToken()).role()).isEqualTo(MemberRole.ADMIN);
        assertThat(tokens.status()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void 같은_Refresh로_동시에_재발급하면_먼저_지운_요청만_성공한다() {
        givenStoredRefresh("old-token", NOW.plusDays(3));
        given(refreshTokenRepository.deleteByTokenHash(anyString())).willReturn(0); // 다른 요청이 이미 지움

        assertError(() -> authService.reissue("old-token"), ErrorCode.INVALID_REFRESH_TOKEN);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 만료된_Refresh는_지우고_AUTH_005() {
        givenStoredRefresh("old-token", NOW.minusSeconds(1));
        given(refreshTokenRepository.deleteByTokenHash(anyString())).willReturn(1);

        assertError(() -> authService.reissue("old-token"), ErrorCode.INVALID_REFRESH_TOKEN);
        verify(refreshTokenRepository).deleteByTokenHash(AuthService.sha256("old-token"));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void DB에_없는_Refresh거나_쿠키가_없으면_AUTH_005() {
        given(refreshTokenRepository.findByTokenHash(anyString())).willReturn(Optional.empty());

        assertError(() -> authService.reissue("unknown"), ErrorCode.INVALID_REFRESH_TOKEN);
        assertError(() -> authService.reissue(null), ErrorCode.INVALID_REFRESH_TOKEN);
    }

    // ---------- 로그아웃 ----------

    @Test
    void 로그아웃하면_이_기기의_Refresh만_지운다() {
        authService.logout("my-token");
        verify(refreshTokenRepository).deleteByTokenHash(eq(AuthService.sha256("my-token")));
    }

    @Test
    void 쿠키_없이_로그아웃해도_에러가_나지_않는다() {
        authService.logout(null);
        verify(refreshTokenRepository, never()).deleteByTokenHash(any());
    }
}
