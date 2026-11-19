package com.single.snsanimal.animal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** 동물별 테마 방향 (마스터 데이터). 예: 호랑이 = SPEED +1, ENERGY -1, JUDGE +1 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnimalTheme {

    @EmbeddedId
    private Pk id;

    @MapsId("animalId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "animal_id")
    private Animal animal;

    @MapsId("themeId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "theme_id")
    private TestTheme theme;

    /** +1 또는 -1 */
    @Column(nullable = false)
    private int side;

    /** 복합 PK (animal_id, theme_id) */
    @Getter
    @Embeddable
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Pk implements Serializable {
        private Long animalId;
        private Long themeId;
    }
}
