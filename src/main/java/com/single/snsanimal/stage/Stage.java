package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방(단계). 12간지 순서로 1단계 쥐, 2단계 소 … 동물은 이름표일 뿐이고 진행 순서는 stageNo.
 * 마스터 데이터라 V4 시드로 채우고, id 는 시드에서 직접 지정한다. 정답은 StageAnswer 에 따로 있다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stage {

    @Id
    private Long id;

    @Column(nullable = false, unique = true)
    private int stageNo;

    @Column(nullable = false, unique = true, length = 20)
    private String animalCode;

    @Column(nullable = false, length = 20)
    private String animalName;

    @Column(nullable = false, length = 100)
    private String title;

    /** 퍼즐 본문. 방에 들어온 사람에게만 내려준다 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String puzzle;
}
