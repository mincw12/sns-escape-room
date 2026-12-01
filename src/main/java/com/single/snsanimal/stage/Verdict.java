package com.single.snsanimal.stage;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 바다거북 스프 판정 (PLAN.md 5-6). 판정관은 이 값 중 하나로만 답한다 — 자유 문장을 돌려주지 않으므로
 * 질문으로 정답을 캐낼 수 없다.
 * UNANSWERABLE("답할 수 없습니다")은 뮤즈에 관한 질문, 판정관 버전에 관한 질문에만 쓴다 (1부 작업명세 2-2).
 * 질문표에 없어서 판정하지 못한 질문(ROOM_005 "다시 물어 주세요")과는 다르다.
 */
@Getter
@RequiredArgsConstructor
public enum Verdict {
    YES("예"),
    NO("아니요"),
    IRRELEVANT("상관없습니다"),
    UNANSWERABLE("답할 수 없습니다");

    /** 화면에 보이는 답. 2단계는 뮤즈, 4·6단계는 판정관 ver.3 이 같은 말로 답한다 */
    private final String text;
}
