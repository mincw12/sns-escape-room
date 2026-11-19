package com.single.snsanimal.global.security;

import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * 로그인한 사용자 정보 (Access 토큰에서 꺼낸 값). 컨트롤러에서 @AuthenticationPrincipal AuthMember 로 받는다.
 * DB를 다시 조회하지 않으므로 status 는 토큰 발급 시점 값이다 → 상태가 바뀌면 토큰을 새로 발급해야 한다.
 */
public record AuthMember(Long memberId, MemberRole role, MemberStatus status) {

    /** 권한 판단에 쓰는 값: ROLE_USER / ROLE_ADMIN + STATUS_ONBOARDING / STATUS_ACTIVE */
    public List<GrantedAuthority> authorities() {
        return List.of(
                new SimpleGrantedAuthority("ROLE_" + role.name()),
                new SimpleGrantedAuthority("STATUS_" + status.name())
        );
    }
}
