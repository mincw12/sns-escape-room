package com.single.snsanimal.stage;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 바다거북 스프 판정 (PLAN.md 5-6). 판정관은 이 값 중 하나로만 답한다 — 자유 문장을 돌려주지 않으므로
 * 질문으로 정답을 캐낼 수 없다.
 * UNANSWERABLE("그건 답할 수 없어요")은 도시 시스템·뮤즈 자신에 관한 질문에만 쓴다 —
 * 거짓말은 하지 않지만 숨기는 뮤즈 (PLAN.md 5-6, 2026-11-25 결정).
 */
@Getter
@RequiredArgsConstructor
public enum Verdict {
    YES("예"),
    NO("아니오"),
    IRRELEVANT("상관없음"),
    UNANSWERABLE("그건 답할 수 없어요");

    /** 뮤즈가 화면에서 하는 말 */
    private final String text;
}
