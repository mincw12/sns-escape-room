package com.single.snsanimal.global.security;

import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 관리자 API(/api/admin/**, /actuator/**)는 토큰의 역할만 믿지 않고, 요청마다 DB 에서 "지금도 ACTIVE 인 관리자인지" 확인한다.
 * Access 토큰은 30분 동안 유효해서, 토큰만 보면 그 사이에 관리자를 해제하거나 탈퇴해도 계속 관리자 API 를 쓸 수 있다.
 * 관리자 요청은 많지 않으므로 요청마다 회원 한 명을 읽는 비용은 문제 되지 않는다.
 * SecurityConfig 에서 토큰 검사(ROLE_ADMIN + STATUS_ACTIVE)와 함께 건다 (둘 다 통과해야 한다).
 */
@Component
@RequiredArgsConstructor
public class ActiveAdminAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final MemberRepository memberRepository;

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context) {
        Authentication auth = authentication.get();
        if (auth == null || !(auth.getPrincipal() instanceof AuthMember me)) {
            return new AuthorizationDecision(false);
        }
        boolean activeAdmin = memberRepository.findById(me.memberId())
                .map(m -> m.isAdmin() && m.getStatus() == MemberStatus.ACTIVE)
                .orElse(false);
        return new AuthorizationDecision(activeAdmin);
    }
}
