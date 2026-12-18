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

/** 4단계 수식 신호등의 문제 한 판 (V22). 기회를 다 쓰면 FAILED → 새 문제로 다시 */
@Getter
@Entity
@Table(name = "puzzle_equation_round")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EquationRound extends BaseTimeEntity {

    public static final String PLAYING = "PLAYING";
    public static final String CLEARED = "CLEARED";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long playId;

    @Column(nullable = false)
    private int problemNo;

    @Column(nullable = false)
    private int attemptsLeft;

    @Column(nullable = false, length = 20)
    private String status;

    public static EquationRound start(Long playId, int problemNo, int attempts) {
        EquationRound r = new EquationRound();
        r.playId = playId;
        r.problemNo = problemNo;
        r.attemptsLeft = attempts;
        r.status = PLAYING;
        return r;
    }

    public boolean isPlaying() {
        return PLAYING.equals(status);
    }

    /** 한 번 추측: 모두 초록이면 CLEARED, 기회를 다 쓰면 FAILED */
    void use(boolean allGreen) {
        attemptsLeft--;
        if (allGreen) {
            status = CLEARED;
        } else if (attemptsLeft <= 0) {
            status = FAILED;
        }
    }
}
