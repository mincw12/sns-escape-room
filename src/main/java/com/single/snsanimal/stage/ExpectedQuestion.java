package com.single.snsanimal.stage;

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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 바다거북 스프 예상 질문표의 한 줄 (질문 → 판정). 관리자 API 로 넣는다. 플레이어에게 목록으로 보여 주지 않는다 */
@Getter
@Entity
@Table(name = "stage_expected_question")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExpectedQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 300)
    private String question;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict verdict;

    private ExpectedQuestion(Stage stage, int seq, String question, Verdict verdict) {
        this.stage = stage;
        this.seq = seq;
        this.question = question;
        this.verdict = verdict;
    }

    public static ExpectedQuestion of(Stage stage, int seq, String question, Verdict verdict) {
        return new ExpectedQuestion(stage, seq, question, verdict);
    }
}
