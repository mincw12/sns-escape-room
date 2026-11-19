package com.single.snsanimal.animaltest;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 테스트 모드별 출제 구성과 숨은 보너스 (설계서 5.2). DB가 아니라 코드 설정값으로 둔다.
 * 보너스는 SPEED 테마의 한쪽 점수에만 곱한다 (합친 뒤 곱하면 안 됨, 설계서 5.4).
 */
@Getter
@RequiredArgsConstructor
public enum TestMode {

    FAST(1, 2, 3, 1.5, 1.0),
    NORMAL(3, 6, 9, 1.0, 1.0),
    SLOW(9, 18, 27, 1.0, 1.25);

    /** 조건 1개 / 2개 / 3개 문항 출제 수 */
    private final int oneConditionCount;
    private final int twoConditionCount;
    private final int threeConditionCount;

    /** SPEED + 쪽(직진) 점수 배율 */
    private final double speedPositiveMultiplier;
    /** SPEED - 쪽(신중) 점수 배율 */
    private final double speedNegativeMultiplier;

    public int totalCount() {
        return oneConditionCount + twoConditionCount + threeConditionCount;
    }

    /** conditionCount(1~3)에 해당하는 출제 수 */
    public int countFor(int conditionCount) {
        return switch (conditionCount) {
            case 1 -> oneConditionCount;
            case 2 -> twoConditionCount;
            case 3 -> threeConditionCount;
            default -> throw new IllegalArgumentException("조건 개수는 1~3: " + conditionCount);
        };
    }
}
