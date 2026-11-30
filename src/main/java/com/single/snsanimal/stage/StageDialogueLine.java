package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 뮤즈와의 대화 대본 한 줄 (PLAN.md 5-7). 대본 전체는 DialogueScript 로 묶어서 다룬다.
 * 이야기가 들어 있으므로 시드가 아니라 관리자 API 로 넣는다.
 */
@Getter
@Entity
@Table(name = "stage_dialogue")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageDialogueLine {

    public enum Kind {
        /** 뮤즈 대사 */
        MUSE,
        /** 플레이어가 고를 수 있는 문장 (자동완성 후보) */
        REPLY
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Column(nullable = false)
    private int stepNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 500)
    private String text;

    /** REPLY 만: 열쇠 낱말 (쉼표로 이음). 이 낱말을 쳐야 그 문장이 자동완성에 뜬다 ({@link Keywords}) */
    @Column(length = Keywords.COLUMN_LENGTH)
    private String keywords;

    private StageDialogueLine(Stage stage, int stepNo, Kind kind, int seq, String text, List<String> keywords) {
        this.stage = stage;
        this.stepNo = stepNo;
        this.kind = kind;
        this.seq = seq;
        this.text = text;
        this.keywords = Keywords.join(keywords);
    }

    public static StageDialogueLine of(Stage stage, int stepNo, Kind kind, int seq, String text) {
        return new StageDialogueLine(stage, stepNo, kind, seq, text, List.of());
    }

    /** 플레이어가 고를 수 있는 문장 + 열쇠 낱말 */
    public static StageDialogueLine reply(Stage stage, int stepNo, int seq, String text, List<String> keywords) {
        return new StageDialogueLine(stage, stepNo, Kind.REPLY, seq, text, keywords);
    }

    public List<String> keywordList() {
        return Keywords.split(keywords);
    }
}
