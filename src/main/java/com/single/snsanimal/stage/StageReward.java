package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * 방을 깨면 보관함에 들어가는 보상 (방마다 하나, 1부 작업 명세 1-1).
 * - CARD: 바늘 카드. hand 가 어느 바늘인지. 화면이 직접 그린다 (이미지 없음)
 * - PICTURE: 그 방의 1번 이미지. clockTime 은 그림 위에 겹쳐 그릴 시계 시각 (없으면 시계 없음)
 * 회원별로 저장하지 않는다 — 탈출한 방의 보상이 곧 그 회원의 보관함이다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageReward {

    public static final int MAX_NAME_LENGTH = 30;

    public enum Kind { CARD, PICTURE }

    @Id
    private Long stageId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id")
    private Stage stage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    @Column(nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ClockHand hand;

    @Column(name = "clock_time")
    private LocalTime clockTime;

    private StageReward(Stage stage) {
        this.stage = stage;
    }

    public static StageReward card(Stage stage, String name, ClockHand hand) {
        StageReward reward = new StageReward(stage);
        reward.changeToCard(name, hand);
        return reward;
    }

    public static StageReward picture(Stage stage, String name, LocalTime clockTime) {
        StageReward reward = new StageReward(stage);
        reward.changeToPicture(name, clockTime);
        return reward;
    }

    public void changeToCard(String name, ClockHand hand) {
        this.kind = Kind.CARD;
        this.name = name;
        this.hand = hand;
        this.clockTime = null;
    }

    public void changeToPicture(String name, LocalTime clockTime) {
        this.kind = Kind.PICTURE;
        this.name = name;
        this.hand = null;
        this.clockTime = clockTime;
    }
}
