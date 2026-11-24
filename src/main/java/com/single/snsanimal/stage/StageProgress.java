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

import java.time.Duration;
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

    /** 뮤즈와의 대화를 어디까지 진행했는지 (DialogueScript 의 단계 번호, PLAN.md 5-7) */
    @Column(nullable = false)
    private int dialogueStep;

    /** 연 힌트 개수 (앞에서부터) */
    @Column(nullable = false)
    private int hintsOpened;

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

    // ---------- 정답 시도 구간 (PLAN.md 5-3) ----------

    /** 한 구간에서 낼 수 있는 횟수 */
    public static final int MAX_ATTEMPTS = 10;
    /** 첫 시도부터 이 시간이 한 구간 */
    public static final Duration ATTEMPT_WINDOW = Duration.ofHours(1);

    /** now 가 지금 구간 안인지. 아직 시도한 적 없거나 구간이 끝났으면 false */
    public boolean isWindowOpen(LocalDateTime now) {
        return windowStartedAt != null && now.isBefore(windowResetAt());
    }

    /** 구간이 끝나는(횟수가 다시 10번이 되는) 시각. 시도한 적 없으면 null */
    public LocalDateTime windowResetAt() {
        return windowStartedAt == null ? null : windowStartedAt.plus(ATTEMPT_WINDOW);
    }

    /** 제출 직전에 부른다: 열린 구간이 없으면 지금부터 새 구간을 시작한다 */
    public void startWindowIfClosed(LocalDateTime now) {
        if (!isWindowOpen(now)) {
            this.windowStartedAt = now;
        }
    }

    /** 뮤즈와의 대화에서 한 단계 나아간다 */
    public void advanceDialogue() {
        this.dialogueStep++;
    }

    /** 힌트를 하나 더 연다 */
    public void openHint() {
        this.hintsOpened++;
    }

    /** 정답을 맞혀 방을 나간다. 다음 방 진행 행은 서비스가 만든다 */
    public void escape(LocalDateTime now) {
        if (!isInProgress()) {
            throw new IllegalStateException("진행 중인 방만 탈출할 수 있습니다.");
        }
        this.status = StageProgressStatus.ESCAPED;
        this.escapedAt = now;
    }
}
