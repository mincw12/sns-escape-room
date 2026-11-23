package com.single.snsanimal.stage;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 회원별 방 진행. 가입하면 1단계 IN_PROGRESS 가 생기고, 탈출하면 ESCAPED + 다음 단계 IN_PROGRESS.
 * 테이블의 생성 컬럼 in_progress_member_id (진행 중 단계 회원당 하나 보장)는 DB 가 계산하므로 매핑하지 않는다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageProgress extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StageProgressStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime escapedAt;

    /**
     * 정답 시도 구간의 시작 (첫 시도 시각, PLAN.md 5-3). 아직 시도하지 않았으면 null.
     * 구간 안에서 쓴 횟수는 저장하지 않고 answer_attempt 를 센다.
     */
    private LocalDateTime windowStartedAt;

    private StageProgress(Member member, Stage stage, LocalDateTime now) {
        this.member = member;
        this.stage = stage;
        this.status = StageProgressStatus.IN_PROGRESS;
        this.startedAt = now;
    }

    /** 방에 들어간다 (가입 시 1단계, 탈출 시 다음 단계) */
    public static StageProgress start(Member member, Stage stage, LocalDateTime now) {
        return new StageProgress(member, stage, now);
    }

    public boolean isInProgress() {
        return status == StageProgressStatus.IN_PROGRESS;
    }
}
