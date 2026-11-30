package com.single.snsanimal.stage;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import com.single.snsanimal.member.Member;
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
 * 정답 제출 기록 (언제, 무엇을, 성공 여부). 한 번 쓰고 수정하지 않는다.
 * DB 복합 FK (member_id, stage_id) → stage_progress: 들어간 적 없는 방에는 제출할 수 없다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnswerAttempt extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    /** 사용자가 낸 값 (정규화 전 원문) */
    /** 제출 원문 컬럼 길이. 빈칸 정답은 빈칸을 " / " 로 이어 이 길이까지 남긴다 */
    public static final int MAX_SUBMITTED_LENGTH = 100;

    @Column(nullable = false, length = MAX_SUBMITTED_LENGTH, updatable = false)
    private String submitted;

    @Column(nullable = false, updatable = false)
    private boolean correct;

    private AnswerAttempt(Member member, Stage stage, String submitted, boolean correct) {
        this.member = member;
        this.stage = stage;
        this.submitted = submitted;
        this.correct = correct;
    }

    public static AnswerAttempt of(Member member, Stage stage, String submitted, boolean correct) {
        return new AnswerAttempt(member, stage, submitted, correct);
    }
}
