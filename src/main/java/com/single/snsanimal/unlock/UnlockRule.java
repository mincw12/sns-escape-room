package com.single.snsanimal.unlock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 서브 동물 해금 기준 (마스터 데이터). 임시값: 1단계 15 / 2단계 60 / 3단계 140 경험치.
 * 남은 해금 기회 = 달성한 단계 수 − 이미 해금한 서브 동물 수 (저장하지 않고 계산)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UnlockRule {

    @Id
    private int step;

    @Column(nullable = false)
    private int requiredExp;

    @Column(nullable = false, length = 100)
    private String description;
}
