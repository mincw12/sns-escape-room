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

    /** 관리자 JSON 의 key (V27). 내용을 다시 넣을 때 같은 key 의 행을 고쳐서 판 기록을 살린다 */
    @Column(name = "content_key", nullable = false, length = 30)
    private String contentKey;

    @Column(nullable = false, length = 200)
    private String text;

    @Column(nullable = false)
    private int opensAtStage;

    /** 이 단서를 얻으면 모두에게 보내지는 질문 (V28). 플레이어가 고르는 질문 목록에는 없다 */
    private Long broadcastClueId;

    public MysteryQuestion asBroadcast(Long clueId) {
        this.broadcastClueId = clueId;
        return this;
    }

    public boolean isBroadcast() {
        return broadcastClueId != null;
    }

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

    public MysteryQuestion withKey(String key) {
        this.contentKey = key;
        return this;
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 key) */
    public void update(int seq, String text, int opensAtStage, List<String> keywords) {
        this.seq = seq;
        this.text = text;
        this.opensAtStage = opensAtStage;
        this.keywords.clear();
        this.keywords.addAll(keywords);
    }
}
