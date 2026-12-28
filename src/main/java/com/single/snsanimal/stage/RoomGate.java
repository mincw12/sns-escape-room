package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.TestAccounts;

/**
 * 준비 중인 방 (V16) 막기. 방이 준비 중이면 일반 회원은 문제 · 정답 · 힌트 · 이미지 · 대화 · 질문을 쓸 수 없다 (ROOM_014).
 * 관리자와 테스트 계정은 그대로 풀어 본다 (고친 방을 공개 전에 확인하려고).
 */
public final class RoomGate {

    private RoomGate() {
    }

    /** 이 회원에게 이 방이 막혀 있는지: 준비 중이거나 테마가 숨겨졌고(V27) 일반 회원 */
    public static boolean isClosedFor(Stage stage, Member member) {
        return (stage.isPreparing() || stage.isThemeHidden()) && !canTest(member);
    }

    /** 준비 중이고 일반 회원이면 ROOM_PREPARING */
    public static void assertOpen(StageProgress progress) {
        if (isClosedFor(progress.getStage(), progress.getMember())) {
            throw new BusinessException(ErrorCode.ROOM_PREPARING);
        }
    }

    /** 관리자 · 테스트 계정 (공개 전 머더 미스터리 사건에도 쓴다) */
    public static boolean canTest(Member member) {
        return member.getRole() == MemberRole.ADMIN || TestAccounts.isTestEmail(member.getEmail());
    }
}
