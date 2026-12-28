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

    /** 관리자가 내용을 다시 넣을 때 (같은 key) */
    public void update(int seq, String name, String role, String defaultLine) {
        this.seq = seq;
        this.name = name;
        this.role = role;
        this.defaultLine = defaultLine;
    }
}
