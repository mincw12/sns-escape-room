package com.single.snsanimal.animal;

/** 성향 테마. +1 / -1 방향의 의미는 test_theme.positive_label / negative_label */
public enum ThemeCode {
    /** +1 직진 / -1 신중 (FAST·SLOW 모드 보너스 대상) */
    SPEED,
    /** +1 함께 / -1 혼자 */
    ENERGY,
    /** +1 마음 / -1 머리 */
    JUDGE
}
