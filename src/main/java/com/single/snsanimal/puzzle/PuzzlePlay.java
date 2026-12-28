package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 회원의 퍼즐 진행 (V22). 회원 · 묶음마다 하나. 단계는 앞으로만 간다 */
@Getter
@Entity
@Table(name = "puzzle_play")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PuzzlePlay extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long setId;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private int currentStage;

    private LocalDateTime clearedAt;

    private static final int DAILY_LIMIT = 3;
    private LocalDate endingDay;
    private int endingAttempts;
    private LocalDateTime endingOpenedAt;

    int remaining(LocalDate today) {
        return DAILY_LIMIT - (today.equals(endingDay) ? endingAttempts : 0);
    }

    boolean tryEnding(LocalDateTime now, boolean correct) {
        LocalDate today = now.toLocalDate();
        if (!isCleared() || endingOpenedAt != null || remaining(today) == 0) return false;
        if (!today.equals(endingDay)) {
            endingDay = today;
            endingAttempts = 0;
        }
        endingAttempts++;
        if (correct) endingOpenedAt = now;
        return correct;
    }

    public static PuzzlePlay start(Long setId, Long memberId) {
        PuzzlePlay p = new PuzzlePlay();
        p.setId = setId;
        p.memberId = memberId;
        p.currentStage = 1;
        return p;
    }

    public boolean isCleared() {
        return clearedAt != null;
    }

    /** 지금 단계를 깸: 다음 단계로 (마지막 단계는 clear) */
    void advance() {
        if (currentStage < PuzzleRules.LAST_STAGE) {
            currentStage++;
        }
    }

    void clear(LocalDateTime now) {
        this.clearedAt = now;
    }
}
