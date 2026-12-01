package com.single.snsanimal.admin;

import com.single.snsanimal.auth.LoginAttemptLimiter;
import com.single.snsanimal.auth.RefreshTokenRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberSanction;
import com.single.snsanimal.member.MemberSanctionRepository;
import com.single.snsanimal.member.SanctionType;
import com.single.snsanimal.member.WithdrawalService;
import com.single.snsanimal.stage.StageProgressRepository;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminMemberServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 12, 0);
    private static final long ADMIN = 1L;
    private static final long USER = 2L;
    private static final long OTHER_ADMIN = 3L;
    private static final String PW = "admin-pw"; // 관리자 본인 비밀번호
    private final Clock clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);

    @Mock MemberRepository memberRepository;
    @Mock MemberSanctionRepository memberSanctionRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock WithdrawalService withdrawalService;
    @Mock AdminActionLogRepository adminActionLogRepository;
    @Mock PasswordEncoder passwordEncoder;

    AdminMemberService service;
    AdminReauth adminReauth;
    Member admin;
    Member user;
    Member otherAdmin;

    @BeforeEach
    void setUp() {
        adminReauth = new AdminReauth(memberRepository, passwordEncoder, new LoginAttemptLimiter(clock), clock);
        service = new AdminMemberService(memberRepository, memberSanctionRepository, stageProgressRepository,
                refreshTokenRepository, withdrawalService, adminActionLogRepository, adminReauth, clock);
        admin = member(ADMIN, "admin1", MemberRole.ADMIN);
        user = member(USER, "user1", MemberRole.USER);
        otherAdmin = member(OTHER_ADMIN, "admin2", MemberRole.ADMIN);
        lenient().when(memberRepository.findById(ADMIN)).thenReturn(Optional.of(admin));
        lenient().when(memberRepository.findById(USER)).thenReturn(Optional.of(user));
        lenient().when(memberRepository.findById(OTHER_ADMIN)).thenReturn(Optional.of(otherAdmin));
        lenient().when(memberRepository.getReferenceById(ADMIN)).thenReturn(admin);
        lenient().when(passwordEncoder.matches(PW, "hash")).thenReturn(true);
        lenient().when(memberSanctionRepository.save(any())).thenAnswer(inv -> {
            MemberSanction saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L); // DB 가 매기는 id 대신
            return saved;
        });
    }

    private static Member member(long id, String loginId, MemberRole role) {
        Member m = Member.signup(loginId, loginId + "@test.com", "hash", loginId);
        ReflectionTestUtils.setField(m, "id", id);
        ReflectionTestUtils.setField(m, "role", role);
        return m;
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ---------- 제재 ----------

    @Test
    void 글쓰기_금지는_기간만큼_걸고_작업_기록을_남긴다() {
        var result = service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, 7, " 스포 반복 ", PW);

        assertThat(result.getEndsAt()).isEqualTo(NOW.plusDays(7));
        assertThat(result.getReason()).isEqualTo("스포 반복");
        assertThat(result.getActive()).isTrue();
        verify(refreshTokenRepository, never()).deleteAllByMemberId(anyLong()); // 글쓰기 금지는 로그아웃시키지 않는다
        ArgumentCaptor<AdminActionLog> log = ArgumentCaptor.forClass(AdminActionLog.class);
        verify(adminActionLogRepository).save(log.capture());
        assertThat(log.getValue().getAction()).isEqualTo(AdminActionLog.Action.SANCTION);
        assertThat(log.getValue().getTargetId()).isEqualTo(USER);
        assertThat(log.getValue().getDetail()).contains("WRITE_BAN", "7일", "스포 반복");
    }

    @Test
    void 계정_정지는_모든_기기에서_로그아웃시키고_영구도_된다() {
        var result = service.sanction(ADMIN, USER, SanctionType.SUSPEND, null, "도배", PW);

        assertThat(result.getEndsAt()).isNull();
        verify(refreshTokenRepository).deleteAllByMemberId(USER);
    }

    @Test
    void 관리자는_관리자와_자기_자신을_제재할_수_없다() {
        assertError(() -> service.sanction(ADMIN, OTHER_ADMIN, SanctionType.SUSPEND, 1, "x", PW), ErrorCode.CANNOT_MANAGE_ADMIN);
        assertError(() -> service.sanction(ADMIN, ADMIN, SanctionType.SUSPEND, 1, "x", PW), ErrorCode.CANNOT_MANAGE_ADMIN);
        verify(memberSanctionRepository, never()).save(any());
        verify(adminActionLogRepository, never()).save(any());
    }

    @Test
    void 기간은_1_7_30일과_영구만() {
        assertError(() -> service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, 3650, "x", PW), ErrorCode.INVALID_INPUT);
        verify(memberSanctionRepository, never()).save(any());
    }

    @Test
    void 탈퇴한_회원은_제재할_수_없다() {
        user.withdraw();

        assertError(() -> service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, 1, "x", PW), ErrorCode.MEMBER_NOT_FOUND);
    }

    // ---------- 해제 ----------

    @Test
    void 걸려_있는_제재만_해제하고_기록한다() {
        MemberSanction sanction = MemberSanction.impose(user, SanctionType.WRITE_BAN, "x", NOW.minusDays(1), 7, admin);
        ReflectionTestUtils.setField(sanction, "id", 10L);
        given(memberSanctionRepository.findById(10L)).willReturn(Optional.of(sanction));

        service.lift(ADMIN, 10L, "오해");

        assertThat(sanction.isActive(NOW)).isFalse();
        assertThat(sanction.getLiftedBy()).isSameAs(admin);
        verify(adminActionLogRepository).save(any());
    }

    @Test
    void 이미_끝난_제재는_해제할_수_없다() {
        MemberSanction ended = MemberSanction.impose(user, SanctionType.WRITE_BAN, "x", NOW.minusDays(10), 1, admin);
        given(memberSanctionRepository.findById(10L)).willReturn(Optional.of(ended));

        assertError(() -> service.lift(ADMIN, 10L, null), ErrorCode.SANCTION_NOT_FOUND);
    }

    // ---------- 강제 탈퇴 ----------

    @Test
    void 강제_탈퇴는_사유가_필요하고_익명화_전_아이디를_기록한다() {
        assertError(() -> service.forceWithdraw(ADMIN, USER, " ", PW), ErrorCode.INVALID_INPUT);

        service.forceWithdraw(ADMIN, USER, "광고 계정", PW);

        verify(withdrawalService).forceWithdraw(user);
        ArgumentCaptor<AdminActionLog> log = ArgumentCaptor.forClass(AdminActionLog.class);
        verify(adminActionLogRepository).save(log.capture());
        assertThat(log.getValue().getDetail()).contains("user1", "광고 계정");
    }

    @Test
    void 관리자는_강제_탈퇴시킬_수_없다() {
        assertError(() -> service.forceWithdraw(ADMIN, OTHER_ADMIN, "x", PW), ErrorCode.CANNOT_MANAGE_ADMIN);
        verify(withdrawalService, never()).forceWithdraw(any());
    }

    // ---------- 위험한 작업은 비밀번호 다시 확인 ----------

    @Test
    void 계정_정지와_영구_제재는_관리자_비밀번호가_맞아야_한다() {
        assertError(() -> service.sanction(ADMIN, USER, SanctionType.SUSPEND, 7, "x", "wrong"), ErrorCode.PASSWORD_MISMATCH);
        assertError(() -> service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, null, "x", null), ErrorCode.PASSWORD_MISMATCH);
        verify(memberSanctionRepository, never()).save(any());
        verify(refreshTokenRepository, never()).deleteAllByMemberId(anyLong());
    }

    @Test
    void 기간이_있는_글쓰기_금지는_최근_10분_안에_비밀번호를_확인했으면_다시_묻지_않는다() {
        // 확인한 적 없음 → 거절
        assertError(() -> service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, 1, "x", null), ErrorCode.ADMIN_REAUTH_REQUIRED);
        verify(memberSanctionRepository, never()).save(any());

        adminReauth.confirm(ADMIN, PW);
        service.sanction(ADMIN, USER, SanctionType.WRITE_BAN, 1, "x", null);

        verify(memberSanctionRepository).save(any());
    }

    @Test
    void 비밀번호를_받는_작업이_성공하면_10분_동안_확인된_상태가_된다() {
        service.sanction(ADMIN, USER, SanctionType.SUSPEND, 7, "도배", PW);

        assertThat(adminReauth.isConfirmed(ADMIN)).isTrue();
    }

    @Test
    void 강제_탈퇴는_비밀번호가_틀리면_탈퇴시키지_않는다() {
        assertError(() -> service.forceWithdraw(ADMIN, USER, "광고", "wrong"), ErrorCode.PASSWORD_MISMATCH);
        verify(withdrawalService, never()).forceWithdraw(any());
    }

    @Test
    void 비밀번호를_5번_틀리면_맞는_비밀번호도_15분간_막는다() {
        for (int i = 0; i < 5; i++) {
            assertError(() -> service.forceWithdraw(ADMIN, USER, "광고", "wrong"), ErrorCode.PASSWORD_MISMATCH);
        }
        assertError(() -> service.forceWithdraw(ADMIN, USER, "광고", PW), ErrorCode.LOGIN_TOO_MANY_ATTEMPTS);
        verify(withdrawalService, never()).forceWithdraw(any());
    }

    // ---------- 도우미 ----------

    @Test
    void 이메일은_첫_글자와_도메인만_보여_준다() {
        assertThat(AdminMemberService.maskEmail("rabbit01@gmail.com")).isEqualTo("r***@gmail.com");
        assertThat(AdminMemberService.maskEmail("broken")).isEqualTo("***");
    }

    @Test
    void 검색어의_LIKE_특수문자는_글자로_찾는다() {
        assertThat(AdminMemberService.likePattern("a_b%")).isEqualTo("%a\\_b\\%%");
        assertThat(AdminMemberService.likePattern("  ")).isNull();
    }

    @Test
    void 제재는_시작했고_끝나지_않았고_해제되지_않았을_때만_걸려_있다() {
        MemberSanction s = MemberSanction.impose(user, SanctionType.SUSPEND, "x", NOW, 1, admin);
        assertThat(s.isActive(NOW)).isTrue();
        assertThat(s.isActive(NOW.plusDays(1))).isFalse(); // 끝나는 시각부터는 풀림
        assertThat(MemberSanction.impose(user, SanctionType.SUSPEND, "x", NOW, null, admin).isActive(NOW.plusYears(10))).isTrue();
    }
}
