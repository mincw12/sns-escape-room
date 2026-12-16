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
}
