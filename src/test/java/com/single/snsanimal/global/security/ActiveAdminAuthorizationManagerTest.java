package com.single.snsanimal.global.security;

import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ActiveAdminAuthorizationManagerTest {

    @Mock MemberRepository memberRepository;
    @InjectMocks ActiveAdminAuthorizationManager manager;

    /** 토큰에는 늘 "ACTIVE 관리자"라고 적혀 있다 (토큰은 30분 동안 바뀌지 않는다) */
    private static Authentication adminToken() {
        AuthMember me = new AuthMember(1L, MemberRole.ADMIN, MemberStatus.ACTIVE);
        return new UsernamePasswordAuthenticationToken(me, null, me.authorities());
    }

    private static Member member(MemberRole role) {
        Member m = Member.signup("ad123", "ad@test.com", "hash", "관리자");
        ReflectionTestUtils.setField(m, "id", 1L);
        ReflectionTestUtils.setField(m, "role", role);
        return m;
    }

    private boolean granted() {
        return manager.authorize(ActiveAdminAuthorizationManagerTest::adminToken, null).isGranted();
    }

    @Test
    void DB_에서도_ACTIVE_관리자면_통과() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member(MemberRole.ADMIN)));

        assertThat(granted()).isTrue();
    }

    @Test
    void 토큰은_관리자여도_DB_에서_관리자가_해제됐으면_막는다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member(MemberRole.USER)));

        assertThat(granted()).isFalse();
    }

    @Test
    void 토큰은_ACTIVE_여도_DB_에서_탈퇴했으면_막는다() {
        Member withdrawn = member(MemberRole.ADMIN);
        withdrawn.withdraw();
        given(memberRepository.findById(1L)).willReturn(Optional.of(withdrawn));

        assertThat(granted()).isFalse();
    }

    @Test
    void 없는_회원이거나_로그인하지_않았으면_막는다() {
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertThat(granted()).isFalse();
        assertThat(manager.authorize(() -> null, null).isGranted()).isFalse();
    }
}
