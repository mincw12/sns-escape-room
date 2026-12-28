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

    /** 이 말을 들으면 바로 수첩에 들어가는 단서 (V28) */
    private Long givesClueId;

    /**
     * 이 말이 열리는 조건 (V28): 가진 단서 묶음. 묶음(groupNo) 안의 단서는 모두, 묶음끼리는 하나만 있으면 된다.
     * 비어 있으면 조건 없음
     */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "mystery_dialogue_requirement",
            joinColumns = @jakarta.persistence.JoinColumn(name = "dialogue_id"))
    @org.hibernate.annotations.BatchSize(size = 200)
    private java.util.Set<Requirement> requirements = new java.util.LinkedHashSet<>();

    @jakarta.persistence.Embeddable
    public record Requirement(@Column(name = "group_no", nullable = false) int groupNo,
                              @Column(name = "clue_id", nullable = false) Long clueId) {
    }

    public MysteryDialogue giving(Long clueId) {
        this.givesClueId = clueId;
        return this;
    }

    /** 여는 조건을 통째로 바꾼다 (묶음마다 단서 id 들) */
    public MysteryDialogue requiring(java.util.List<? extends java.util.Collection<Long>> groups) {
        this.requirements.clear();
        int no = 0;
        for (var group : groups) {
            ++no;
            for (Long clueId : group) {
                this.requirements.add(new Requirement(no, clueId));
            }
        }
        return this;
    }

    /** 묶음별 단서 id (묶음 번호 순) */
    public java.util.List<java.util.Set<Long>> requirementGroups() {
        java.util.Map<Integer, java.util.Set<Long>> groups = new java.util.TreeMap<>();
        requirements.forEach(r -> groups.computeIfAbsent(r.groupNo(), k -> new java.util.LinkedHashSet<>()).add(r.clueId()));
        return java.util.List.copyOf(groups.values());
    }

    /** 가진 단서로 이 말이 열렸는지 */
    public boolean isOpenWith(java.util.Set<Long> held) {
        return requirements.isEmpty() || requirementGroups().stream().anyMatch(held::containsAll);
    }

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
