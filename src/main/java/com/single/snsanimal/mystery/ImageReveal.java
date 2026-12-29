package com.single.snsanimal.mystery;

/**
 * 사건 그림이 보이는 때 (V30): 처음부터 / 그 단서를 가지면 / 진실 엔딩 뒤 / 히든 문제를 연 뒤 / 히든을 푼 뒤.
 * V32: 표지(COVER) · 인물 그림(AVATAR, clue_key = 인물 key 또는 'muse') — 둘 다 처음부터
 */
public enum ImageReveal {
    ALWAYS, CLUE, ENDING, HIDDEN, SOLVED, COVER, AVATAR;

    /** clue_key 를 쓰는 것 (CLUE = 단서 key, AVATAR = 인물 key) */
    public boolean keyed() {
        return this == CLUE || this == AVATAR;
    }
}
