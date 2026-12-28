package com.single.snsanimal.mystery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 인물이 질문(questionId) 또는 증거(clueId)에 하는 말. 같은 대상에 여러 줄이면 지금 단계 이하에서 opensAtStage 가 가장 큰 줄.
 * noteClueId: 이 말을 수첩에 적으면 생기는 단서 (화면에는 알리지 않는다)
 */
@Getter
@Entity
@Table(name = "mystery_dialogue")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryDialogue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long npcId;

    private Long questionId;

    private Long clueId;

    @Column(nullable = false)
    private int opensAtStage;

    @Column(nullable = false, length = 1000)
    private String line;

    private Long noteClueId;

    public static MysteryDialogue toQuestion(Long npcId, Long questionId, int opensAtStage, String line, Long noteClueId) {
        return of(npcId, questionId, null, opensAtStage, line, noteClueId);
    }

    public static MysteryDialogue toClue(Long npcId, Long clueId, int opensAtStage, String line) {
        return of(npcId, null, clueId, opensAtStage, line, null);
    }

    private static MysteryDialogue of(Long npcId, Long questionId, Long clueId, int opensAtStage, String line,
                                      Long noteClueId) {
        MysteryDialogue d = new MysteryDialogue();
        d.npcId = npcId;
        d.questionId = questionId;
        d.clueId = clueId;
        d.opensAtStage = opensAtStage;
        d.line = line;
        d.noteClueId = noteClueId;
        return d;
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 인물 · 대상 · 열리는 단계) */
    public void update(String line, Long noteClueId) {
        this.line = line;
        this.noteClueId = noteClueId;
    }
}
