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

/** 심문할 수 있는 인물 */
@Getter
@Entity
@Table(name = "mystery_npc")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryNpc {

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

    @Column(nullable = false, length = 30)
    private String name;

    /** 화면에 보이는 한 줄 소개 */
    @Column(length = 100)
    private String role;

    /** 준비되지 않은 질문 · 증거에 하는 말 */
    @Column(nullable = false, length = 500)
    private String defaultLine;

    public static MysteryNpc of(Long caseId, int seq, String name, String role, String defaultLine) {
        MysteryNpc n = new MysteryNpc();
        n.caseId = caseId;
        n.seq = seq;
        n.name = name;
        n.role = role;
        n.defaultLine = defaultLine;
        return n;
    }

    public MysteryNpc withKey(String key) {
        this.contentKey = key;
        return this;
    }

    /**
     * 기본 말 한 줄 (V34): 여러 줄이면 seed(보여 준 단서 · 물은 질문의 id)로 고른다 —
     * 같은 것을 다시 보여 주면 같은 말, 다른 것이면 대개 다른 말
     */
    public String defaultLineFor(long seed) {
        String[] lines = defaultLine.split("\n");
        return lines[(int) Math.floorMod(seed, (long) lines.length)];
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 key) */
    public void update(int seq, String name, String role, String defaultLine) {
        this.seq = seq;
        this.name = name;
        this.role = role;
        this.defaultLine = defaultLine;
    }
}
