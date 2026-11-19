package com.single.snsanimal.member;

import com.single.snsanimal.auth.EmailVerificationRepository;
import com.single.snsanimal.auth.MemberRecoveryRepository;
import com.single.snsanimal.auth.RefreshTokenRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class WithdrawalServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 12, 0);

    @Mock MemberRepository memberRepository;
    @Mock WithdrawnMemberRepository withdrawnMemberRepository;
    @Mock MemberRecoveryRepository memberRecoveryRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock EmailVerificationRepository emailVerificationRepository;
    @Mock PasswordEncoder passwordEncoder;

    WithdrawalService withdrawalService;
    Member member;

    @BeforeEach
    void setUp() {
        withdrawalService = new WithdrawalService(memberRepository, withdrawnMemberRepository, memberRecoveryRepository,
                refreshTokenRepository, emailVerificationRepository, passwordEncoder,
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
        member = Member.signup("rabbit01", "rabbit01@test.com", "stored-hash", "토끼좋아");
        ReflectionTestUtils.setField(member, "id", 42L);
    }

    @Test
    void 탈퇴하면_원래_값은_보관하고_회원_정보는_교체하고_로그인_정보를_모두_지운다() {
        given(memberRepository.findById(42L)).willReturn(Optional.of(member));
        given(passwordEncoder.matches("abcd1234!", "stored-hash")).willReturn(true);

        withdrawalService.withdraw(42L, "abcd1234!");

        // 보관: 바꾸기 전 원래 값
        ArgumentCaptor<WithdrawnMember> kept = ArgumentCaptor.forClass(WithdrawnMember.class);
        verify(withdrawnMemberRepository).save(kept.capture());
        assertThat(kept.getValue().getLoginId()).isEqualTo("rabbit01");
        assertThat(kept.getValue().getEmail()).isEqualTo("rabbit01@test.com");
        assertThat(kept.getValue().getNickname()).isEqualTo("토끼좋아");
        assertThat(kept.getValue().getWithdrawnAt()).isEqualTo(NOW);

        // 회원: 가입 규칙상 일반 회원이 만들 수 없는 값으로 교체
        assertThat(member.getLoginId()).isEqualTo("deleted_42");
        assertThat(member.getEmail()).isEqualTo("deleted_42@withdrawn.local");
        assertThat(member.getNickname()).isEqualTo("탈퇴회원42");
        assertThat(member.getPassword()).isNull();
        assertThat(member.getStatus()).isEqualTo(MemberStatus.WITHDRAWN);

        // 모든 기기 로그아웃 + 민감 정보 정리
        verify(refreshTokenRepository).deleteAllByMemberId(42L);
        verify(memberRecoveryRepository).deleteById(42L);
        verify(emailVerificationRepository).deleteAllByEmail("rabbit01@test.com");
    }

    @Test
    void 비밀번호가_틀리면_MEMBER_008이고_아무것도_바뀌지_않는다() {
        given(memberRepository.findById(42L)).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "stored-hash")).willReturn(false);

        assertThatThrownBy(() -> withdrawalService.withdraw(42L, "wrong"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_MISMATCH);
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ONBOARDING);
        verify(withdrawnMemberRepository, never()).save(any());
        verify(refreshTokenRepository, never()).deleteAllByMemberId(any());
    }

    @Test
    void 이미_탈퇴한_회원은_다시_탈퇴할_수_없다() {
        member.withdraw();
        given(memberRepository.findById(42L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> withdrawalService.withdraw(42L, "abcd1234!"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
    }

    @Test
    void 탈퇴_닉네임이_10자를_넘는_id는_막는다() {
        ReflectionTestUtils.setField(member, "id", 1_000_000L); // "탈퇴회원1000000" = 11자
        assertThatThrownBy(member::withdraw).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 보관_30일이_지나야_삭제_가능하다() {
        WithdrawnMember kept = WithdrawnMember.keep(member, NOW);

        assertThat(kept.isDeletable(NOW.plusDays(30).minusSeconds(1))).isFalse();
        assertThat(kept.isDeletable(NOW.plusDays(30))).isTrue();
    }
}
