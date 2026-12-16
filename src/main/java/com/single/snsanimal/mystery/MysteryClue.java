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
 * 단서. 세 가지로 얻는다:
 * - initial: 처음부터 수첩에 있다
 * - location: 현장 보고로 그곳을 살피면 찾는다 (opensAtStage 부터)
 * - 둘 다 아님: 인물의 말(MysteryDialogue.noteClueId)을 수첩에 적어야 생긴다. 화면에는 단서로 보이지 않는다
 */
@Getter
@Entity
@Table(name = "mystery_clue")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryClue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 50)
    private String name;

    /** 수첩에 적히는 내용 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false)
    private boolean initial;

    @Column(length = 50)
    private String location;

    /** 찾았을 때 보고하는 말 */
    @Column(length = 500)
    private String reportLine;

    @Column(nullable = false)
    private int opensAtStage;

    public static MysteryClue initial(Long caseId, int seq, String name, String body) {
        return of(caseId, seq, name, body, true, null, null, 1);
    }

    public static MysteryClue found(Long caseId, int seq, String name, String body, String location, String reportLine,
                                    int opensAtStage) {
        return of(caseId, seq, name, body, false, location, reportLine, opensAtStage);
    }

    /** 수첩에 적어야 생기는 말 */
    public static MysteryClue statement(Long caseId, int seq, String name, String body) {
        return of(caseId, seq, name, body, false, null, null, 1);
    }

    private static MysteryClue of(Long caseId, int seq, String name, String body, boolean initial, String location,
                                  String reportLine, int opensAtStage) {
        MysteryClue c = new MysteryClue();
        c.caseId = caseId;
        c.seq = seq;
        c.name = name;
        c.body = body;
        c.initial = initial;
        c.location = location;
        c.reportLine = reportLine;
        c.opensAtStage = opensAtStage;
        return c;
    }
}
