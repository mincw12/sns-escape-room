package com.single.snsanimal.member;

import java.util.Set;

/**
 * 테스트 계정 = 이메일 도메인이 test.local · demo.local 인 회원 (aa1~aa8 · ad123 · 시연용 demo01~30).
 * 실제로 메일을 받을 수 없는 도메인이라 가입 이메일 인증을 통과할 수 없다 → 운영에서 일반 회원이 이 도메인으로 가입할 수 없다.
 * 쓰는 곳: 준비 중인 방도 풀어 볼 수 있는 회원(RoomGate), 개발용 단계 이동(DevRoomService)
 */
public final class TestAccounts {

    public static final Set<String> DOMAINS = Set.of("test.local", "demo.local");

    private TestAccounts() {
    }

    public static boolean isTestEmail(String email) {
        if (email == null) {
            return false;
        }
        int at = email.lastIndexOf('@');
        return at > 0 && DOMAINS.contains(email.substring(at + 1));
    }
}
