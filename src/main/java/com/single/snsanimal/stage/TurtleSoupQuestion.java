package com.single.snsanimal.stage;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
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

/** 바다거북 스프에서 플레이어가 한 질문과 판정. 한 번 쓰고 수정하지 않는다 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TurtleSoupQuestion extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Column(nullable = false, length = 300, updatable = false)
    private String question;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private Verdict verdict;

    private TurtleSoupQuestion(Member member, Stage stage, String question, Verdict verdict) {
        this.member = member;
        this.stage = stage;
        this.question = question;
        this.verdict = verdict;
    }

    public static TurtleSoupQuestion of(Member member, Stage stage, String question, Verdict verdict) {
        return new TurtleSoupQuestion(member, stage, question, verdict);
    }
}
