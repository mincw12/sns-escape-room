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
 * 맞대 보기 (V28, PLAN.md 6-8): 수첩의 단서 두 개를 맞대 보면 생기는 단서와 그때 보이는 한 줄.
 * 두 단서는 늘 작은 id 가 clueA (DB CHECK)
 */
@Getter
@Entity
@Table(name = "mystery_combination")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryCombination {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(name = "clue_a_id", nullable = false)
    private Long clueA;

    @Column(name = "clue_b_id", nullable = false)
    private Long clueB;

    /** 맞대 보면 생기는 단서. null = 단서 없이 문구만 (V33, 관련 있는 짝의 짧은 추리) */
    @Column(name = "result_clue_id")
    private Long resultClueId;

    @Column(nullable = false, length = 500)
    private String line;

    public static MysteryCombination of(Long caseId, Long clue1, Long clue2, Long resultClueId, String line) {
        MysteryCombination c = new MysteryCombination();
        c.caseId = caseId;
        c.clueA = Math.min(clue1, clue2);
        c.clueB = Math.max(clue1, clue2);
        c.resultClueId = resultClueId;
        c.line = line;
        return c;
    }

    /** 이 두 단서의 짝인지 (순서 상관없이) */
    public boolean matches(Long x, Long y) {
        return x != null && y != null && Math.min(x, y) == clueA && Math.max(x, y) == clueB;
    }
}
