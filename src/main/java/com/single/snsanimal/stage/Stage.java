package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방(단계). 부(部)에 속하고, 부 안에서 stageNo 순서로 진행한다. 화면에는 'N단계'로만 보인다 (PLAN.md 5-1).
 * 마스터 데이터라 V4 시드로 채우고, id 는 시드에서 직접 지정한다. 정답은 StageAnswer 에 따로 있다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stage {

    @Id
    private Long id;

    @Column(nullable = false)
    private int partNo;

    @Column(nullable = false)
    private int stageNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StageType stageType;

    /** 퍼즐 본문. 방에 들어온 사람에게만 내려준다 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String puzzle;
}
