/**
 * 방(단계) 화면 표시. 방은 'N단계'로만 부른다 — 이름·동물은 쓰지 않는다 (PLAN.md 5-1).
 */
const Stages = {
    TYPE_LABEL: {
        TUTORIAL: '튜토리얼',
        TURTLE_SOUP: '바다거북 스프',
        PUZZLE: '방탈출 퍼즐',
        FINALE: '마무리',
    },
    /** 예: "3단계" */
    name(stage) {
        return `${stage.stageNo}단계`;
    },
    /** 예: "1부 · 바다거북 스프" */
    caption(stage) {
        return `${stage.partNo}부 · ${this.TYPE_LABEL[stage.stageType] || ''}`;
    },
};
