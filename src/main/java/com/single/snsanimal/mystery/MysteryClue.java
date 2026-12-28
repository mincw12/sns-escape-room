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

    /** 관리자 JSON 의 key (V27). 내용을 다시 넣을 때 같은 key 의 행을 고쳐서 판 기록을 살린다 */
    @Column(name = "content_key", nullable = false, length = 30)
    private String contentKey;

    @Column(nullable = false, length = 50)
    private String name;

    /** 수첩에 적히는 내용 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false)
    private boolean initial;

    /** 히든 문제를 열면 수첩에 더해지는 자료 (V28) */
    @Column(nullable = false)
    private boolean hidden;

    /** 말 · 맞대 보기 · 모두에게 보낸 질문으로 얻는 단서 (V28) — 처음 · 현장에 없고 수첩에 이름이 보인다 */
    public static MysteryClue given(Long caseId, int seq, String name, String body) {
        return of(caseId, seq, name, body, false, null, null, 1);
    }

    /** 히든 문제 자료 (V28) */
    public static MysteryClue hiddenNote(Long caseId, int seq, String name, String body) {
        MysteryClue c = of(caseId, seq, name, body, false, null, null, 1);
        c.hidden = true;
        return c;
    }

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

    public MysteryClue withKey(String key) {
        this.contentKey = key;
        return this;
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 key). 다른 값은 새 단서의 값으로 바꾼다 */
    public void update(int seq, MysteryClue from) {
        this.seq = seq;
        this.name = from.name;
        this.body = from.body;
        this.initial = from.initial;
        this.hidden = from.hidden;
        this.location = from.location;
        this.reportLine = from.reportLine;
        this.opensAtStage = from.opensAtStage;
    }
}
