/**
 * 방(단계) 동물 코드 → 화면 표시용 이모지. 12간지 순서 (PLAN.md 5-1).
 * 방이 늘어나면 stage 테이블에 데이터를 추가하고, 여기에는 이모지만 있으면 된다 (없으면 🐾).
 */
const AnimalEmoji = {
    RAT: '🐭',
    OX: '🐮',
    TIGER: '🐯',
    RABBIT: '🐰',
    DRAGON: '🐲',
    SNAKE: '🐍',
    HORSE: '🐴',
    SHEEP: '🐑',
    MONKEY: '🐵',
    ROOSTER: '🐔',
    DOG: '🐶',
    PIG: '🐷',
    of(code) {
        return this[code] || '🐾';
    },
};
