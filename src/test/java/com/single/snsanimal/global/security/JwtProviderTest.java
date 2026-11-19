package com.single.snsanimal.global.security;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtProviderTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant NOW = Instant.parse("2026-11-20T03:00:00Z");
    private static final JwtProperties PROPS = new JwtProperties(
            "test-secret-key-that-is-at-least-32-bytes-long", Duration.ofMinutes(30), Duration.ofDays(14), true);

    private JwtProvider providerAt(Instant now) {
        return new JwtProvider(PROPS, Clock.fixed(now, SEOUL));
    }

    private Member member() {
        Member member = Member.signup("rabbit01", "rabbit01@test.com", "hash", "토끼좋아");
        ReflectionTestUtils.setField(member, "id", 7L);
        return member;
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 만든_토큰을_검증하면_회원id_권한_상태가_그대로_나온다() {
        String token = providerAt(NOW).createAccessToken(member());

        AuthMember parsed = providerAt(NOW.plusSeconds(60)).parse(token);

        assertThat(parsed.memberId()).isEqualTo(7L);
        assertThat(parsed.role()).isEqualTo(MemberRole.USER);
        assertThat(parsed.status()).isEqualTo(MemberStatus.ONBOARDING);
    }

    @Test
    void 토큰_내용에는_비밀번호나_이메일이_없다() {
        String token = providerAt(NOW).createAccessToken(member());
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));

        assertThat(payload).doesNotContain("hash", "rabbit01@test.com");
    }

    @Test
    void 만료_시각이_지나면_AUTH_002() {
        String token = providerAt(NOW).createAccessToken(member());
        assertError(() -> providerAt(NOW.plus(Duration.ofMinutes(30))).parse(token), ErrorCode.EXPIRED_TOKEN);
    }

    @Test
    void 내용을_바꾼_토큰은_서명이_안_맞아서_AUTH_003() {
        String token = providerAt(NOW).createAccessToken(member());
        String[] parts = token.split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(parts[1])).replace("USER", "ADMIN").getBytes());

        assertError(() -> providerAt(NOW).parse(parts[0] + "." + forgedPayload + "." + parts[2]),
                ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 다른_키로_서명한_토큰은_AUTH_003() {
        JwtProperties otherKey = new JwtProperties(
                "another-secret-key-that-is-at-least-32-bytes!!", Duration.ofMinutes(30), Duration.ofDays(14), true);
        String token = new JwtProvider(otherKey, Clock.fixed(NOW, SEOUL)).createAccessToken(member());

        assertError(() -> providerAt(NOW).parse(token), ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 서명_없는_alg_none_토큰은_AUTH_003() {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"1\",\"role\":\"ADMIN\",\"status\":\"ACTIVE\",\"exp\":9999999999}".getBytes());

        assertError(() -> providerAt(NOW).parse(header + "." + payload + "."), ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 형식이_깨진_문자열은_AUTH_003() {
        assertError(() -> providerAt(NOW).parse("not-a-jwt"), ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 키가_32바이트보다_짧으면_설정_단계에서_막는다() {
        assertThatThrownBy(() -> new JwtProperties("short", Duration.ofMinutes(30), Duration.ofDays(14), true))
                .isInstanceOf(IllegalStateException.class);
    }
}
