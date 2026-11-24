package com.single.snsanimal.stage;

/** 단계 종류. 방 화면이 이 값에 따라 달라진다 (PLAN.md 5-1) */
public enum StageType {
    /** 1단계: 뮤즈가 방식을 알려 주는 대본 대화 (5-7) */
    TUTORIAL,
    /** 2·4·6단계: 예/아니오 질문으로 경위를 알아내는 문제 (5-6) */
    TURTLE_SOUP,
    /** 3·5단계: 방탈출 퍼즐 + 뮤즈와의 대화 (5-7) */
    PUZZLE,
    /** 7단계: 뮤즈에 관한 추리 */
    FINALE
}
