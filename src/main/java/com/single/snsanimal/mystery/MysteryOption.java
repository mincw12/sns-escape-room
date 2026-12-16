package com.single.snsanimal.mystery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 추리 단계에서 고를 것 하나 (시각 · 사람 …). correct 는 화면에 내려보내지 않는다 */
@Getter
@Entity
@Table(name = "mystery_option")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long stageId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false)
    private boolean correct;

    public static MysteryOption of(Long stageId, int seq, String label, boolean correct) {
        MysteryOption o = new MysteryOption();
        o.stageId = stageId;
        o.seq = seq;
        o.label = label;
        o.correct = correct;
        return o;
    }
}
