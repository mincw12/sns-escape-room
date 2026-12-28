package com.single.snsanimal.escape;

import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.stage.RoomGate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 숨긴 테마 (V27, PLAN.md 6-7): 관리자 · 테스트 계정만 본다. 방탈출 목록 · 채팅방 · 머더 미스터리 · 퍼즐이 같은 기준을 쓴다.
 * (방탈출 방은 Stage.themeHidden 으로 RoomGate 가 막는다)
 */
@Component
@RequiredArgsConstructor
public class ThemeAccess {

    private final EscapeThemeRepository themeRepository;
    private final MemberRepository memberRepository;

    /** 이 회원이 이 테마를 볼 수 있는지 */
    public boolean canSee(Long memberId, EscapeTheme theme) {
        return !theme.isHidden() || isTester(memberId);
    }

    /** 테마 id 로 (없는 테마는 볼 수 없음) */
    public boolean canSee(Long memberId, Long themeId) {
        return themeRepository.findById(themeId).map(t -> canSee(memberId, t)).orElse(false);
    }

    public boolean isTester(Long memberId) {
        return memberId != null && memberRepository.findById(memberId).map(RoomGate::canTest).orElse(false);
    }
}
