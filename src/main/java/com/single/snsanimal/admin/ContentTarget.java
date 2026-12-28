package com.single.snsanimal.admin;

/** 콘텐츠를 넣는 대상 (content_version.target, V27). STAGE = 방탈출 단계 id, MYSTERY · PUZZLE = 테마 id, CASE = 사건 id */
public enum ContentTarget {
    STAGE, MYSTERY, PUZZLE,
    /** 방탈출 테마의 부에 붙은 머더 미스터리 사건 (V29) — 사건 id */
    CASE
}
