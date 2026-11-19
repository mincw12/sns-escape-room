/**
 * 동물 코드 → 화면 표시용 이모지.
 * 이미지 에셋(animal.face_url)이 준비되기 전까지 임시로 쓴다.
 */
const AnimalEmoji = {
    TIGER: '🐯',
    DOG: '🐶',
    FOX: '🦊',
    DOLPHIN: '🐬',
    CAT: '🐱',
    RABBIT: '🐰',
    TURTLE: '🐢',
    PENGUIN: '🐧',
    of(code) {
        return this[code] || '🐾';
    },
};
