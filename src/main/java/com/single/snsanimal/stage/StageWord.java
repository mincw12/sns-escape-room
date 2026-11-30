package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 7단계 메타 퍼즐: 확대한 그림 둘레에 놓는 단어 (1부 작업 명세 8-3).
 * 각도(12시 = 0°, 시계방향)와 거리(확대 원 반지름 대비)로 저장한다 — 화면이 이 값으로 위치를 계산해서 그린다.
 * 정답·오답·가짜 구분은 저장하지 않는다 (겉모습으로 구분되면 안 되고, 화면에 내려가도 알 수 없게).
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageWord {

    public static final int MAX_LENGTH = 30;
    public static final int MAX_PER_STAGE = 40;
    public static final double MIN_DISTANCE = 1.05; // 확대 원과 겹치지 않게
    public static final double MAX_DISTANCE = 3.0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = MAX_LENGTH)
    private String word;

    @Column(nullable = false)
    private double angle;

    @Column(nullable = false)
    private double distance;

    private StageWord(Stage stage, int seq, String word, double angle, double distance) {
        this.stage = stage;
        this.seq = seq;
        this.word = word;
        this.angle = angle;
        this.distance = distance;
    }

    public static StageWord of(Stage stage, int seq, String word, double angle, double distance) {
        return new StageWord(stage, seq, word, angle, distance);
    }
}
