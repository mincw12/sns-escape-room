package com.single.snsanimal.stage;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

/**
 * 바다거북 스프 예상 질문표의 한 줄 (질문 → 판정). 관리자 API 로 넣는다. 판정(verdict)은 플레이어에게 미리 보여 주지 않는다.
 * 질문 자동완성 방에서는 질문 글만 '열린' 것부터 자동완성 후보로 보여 준다: parentSeq 질문을 물어야 열린다 (null = 처음부터)
 */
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

    /** 먼저 물어야 하는 질문의 seq (같은 방). null = 처음부터 열려 있다 */
    private Integer parentSeq;

    /**
     * 열쇠 낱말. 질문 자동완성 방에서 이 낱말을 쳐야 질문이 뜬다 ({@link Keywords}).
     * 낱말 하나 = 행 하나 (stage_expected_question_keyword, V10 정규화). 질문표를 한 번에 읽을 때 묶어서 읽는다 (BatchSize)
     */
    @ElementCollection
    @CollectionTable(name = "stage_expected_question_keyword", joinColumns = @JoinColumn(name = "question_id"))
    @OrderColumn(name = "seq")
    @Column(name = "keyword", nullable = false, length = Keywords.MAX_LENGTH)
    @BatchSize(size = 100)
    private List<String> keywords = new ArrayList<>();

    private ExpectedQuestion(Stage stage, int seq, String question, Verdict verdict, Integer parentSeq,
                             List<String> keywords) {
        this.stage = stage;
        this.seq = seq;
        this.question = question;
        this.verdict = verdict;
        this.parentSeq = parentSeq;
        this.keywords = new ArrayList<>(keywords);
    }

    public static ExpectedQuestion of(Stage stage, int seq, String question, Verdict verdict) {
        return new ExpectedQuestion(stage, seq, question, verdict, null, List.of());
    }

    public static ExpectedQuestion of(Stage stage, int seq, String question, Verdict verdict, Integer parentSeq) {
        return new ExpectedQuestion(stage, seq, question, verdict, parentSeq, List.of());
    }

    public static ExpectedQuestion of(Stage stage, int seq, String question, Verdict verdict, Integer parentSeq,
                                      List<String> keywords) {
        return new ExpectedQuestion(stage, seq, question, verdict, parentSeq, keywords);
    }

    public List<String> keywordList() {
        return List.copyOf(keywords);
    }
}
