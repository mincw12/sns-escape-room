package com.single.snsanimal.stage;

import java.util.List;
import java.util.Optional;

/**
 * 바다거북 스프 판정관 (PLAN.md 5-6, 7-3). 구현체를 설정으로 바꿀 수 있게 인터페이스로 둔다.
 * - 지금: ExpectedQuestionJudge — 예상 질문표에 있는 질문만 판정한다
 * - MVP 5-1: AI 판정관 (진상을 프롬프트에 넣고, JSON 으로 Verdict 하나만 받는다. 실패하면 empty)
 */
public interface TurtleSoupJudge {

    /**
     * @param truth    진상 (서버에만 있는 값)
     * @param expected 예상 질문표
     * @return 판정. 판정하지 못하면 empty (기록하지 않고 "예 또는 아니요로 답할 수 있게 다시 물어 주세요"로 안내한다)
     */
    Optional<Verdict> judge(String truth, List<ExpectedQuestion> expected, String question);
}
