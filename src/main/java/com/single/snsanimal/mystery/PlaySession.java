package com.single.snsanimal.mystery;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 회원의 한 판 (V18). 가진 단서 · 대화 · 수첩은 session_event 로 되살리고, 여기에는 단계 · 걸린 시간 · 엔딩만 둔다.
 * 걸린 시간은 화면이 잰다 (다른 탭에 있거나 설계도를 보는 동안 멈춤). 순위를 만들지 않으니 화면 값을 믿되,
 * 시작부터 지금까지의 시간을 넘지 않게 하고 줄어들지 않게만 한다.
 */
@Getter
@Entity
@Table(name = "play_session")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaySession extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    @Column(nullable = false)
    private int currentStage;

    /** 몇 단계부터 시작한 판인지 (V21). 보통 1, 진실을 본 뒤 '마지막 단계부터 다시' 면 마지막 단계 */
    @Column(nullable = false)
    private int startStage = 1;

    @Column(nullable = false)
    private long elapsedMs;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EndingKind endingKind;

    private Long endingId;

    private LocalDateTime finishedAt;

    /** 재도전 전의 첫 결과 (V19). null 이면 재도전하지 않은 판 */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EndingKind firstEndingKind;

    private LocalDateTime firstFinishedAt;

    public static PlaySession start(Long caseId, Long memberId) {
        PlaySession s = new PlaySession();
        s.caseId = caseId;
        s.memberId = memberId;
        s.status = SessionStatus.PLAYING;
        s.currentStage = 1;
        return s;
    }

    /** 진실을 본 회원의 '마지막 단계부터 다시': 그 단계에서 시작하는 새 판 (수사 기록은 MysteryService 가 옮긴다) */
    public static PlaySession startAt(Long caseId, Long memberId, int stageNo) {
        PlaySession s = start(caseId, memberId);
        s.currentStage = stageNo;
        s.startStage = stageNo;
        return s;
    }

    public boolean isPlaying() {
        return status == SessionStatus.PLAYING;
    }

    /** 끝났거나 버린 판이면 MYSTERY_004 */
    public void assertPlaying() {
        if (!isPlaying()) {
            throw new BusinessException(ErrorCode.MYSTERY_SESSION_FINISHED);
        }
    }

    /** 추리를 맞혀 다음 단계로 */
    void advance() {
        currentStage++;
    }

    /** 범인을 지목해 끝낸다. 엔딩 글이 아직 없으면 endingId = null */
    void finish(EndingKind kind, Long endingId, LocalDateTime now) {
        this.status = SessionStatus.FINISHED;
        this.endingKind = kind;
        this.endingId = endingId;
        this.finishedAt = now;
    }

    public boolean isRetried() {
        return firstEndingKind != null;
    }

    /** 증거 부족으로 끝났고 아직 재도전하지 않았으면 마지막 추리를 한 번 더 할 수 있다 */
    public boolean canRetry() {
        return status == SessionStatus.FINISHED && endingKind == EndingKind.INSUFFICIENT && !isRetried();
    }

    /** 마지막 추리 재도전: 첫 결과를 남기고 다시 진행 중으로 (단계는 마지막 단계 그대로). 안 되면 MYSTERY_008 */
    void retry() {
        if (!canRetry()) {
            throw new BusinessException(ErrorCode.MYSTERY_RETRY_NOT_AVAILABLE);
        }
        this.firstEndingKind = endingKind;
        this.firstFinishedAt = finishedAt;
        this.status = SessionStatus.PLAYING;
        this.endingKind = null;
        this.endingId = null;
        this.finishedAt = null;
    }

    /** 처음부터 다시 하려고 버린다 */
    public void abandon() {
        this.status = SessionStatus.ABANDONED;
    }

    /** 화면이 잰 걸린 시간. 줄어들지 않고, 시작부터 지금까지의 시간을 넘지 않는다 */
    public void recordElapsed(long ms, LocalDateTime now) {
        long capped = Math.max(0, ms);
        if (getCreatedAt() != null) {
            capped = Math.min(capped, Math.max(0, Duration.between(getCreatedAt(), now).toMillis()));
        }
        elapsedMs = Math.max(elapsedMs, capped);
    }
}
