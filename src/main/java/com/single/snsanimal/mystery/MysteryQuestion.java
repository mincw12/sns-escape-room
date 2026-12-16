package com.single.snsanimal.mystery;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 준비된 질문. 직접 묻기는 화면이 친 말을 열쇠 낱말과 비교해 이 질문으로 바꾼다 (AI 없이, 기존 자동완성과 같은 방식)
 */
@Getter
@Entity
@Table(name = "mystery_question")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 200)
    private String text;

    @Column(nullable = false)
    private int opensAtStage;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mystery_question_keyword", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "keyword", length = 20, nullable = false)
    private Set<String> keywords = new LinkedHashSet<>();

    public static MysteryQuestion of(Long caseId, int seq, String text, int opensAtStage, List<String> keywords) {
        MysteryQuestion q = new MysteryQuestion();
        q.caseId = caseId;
        q.seq = seq;
        q.text = text;
        q.opensAtStage = opensAtStage;
        q.keywords.addAll(keywords);
        return q;
    }
}
