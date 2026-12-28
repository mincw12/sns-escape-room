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

/** 추리 단계 (V18). 가장 큰 번호가 범인 지목 단계 */
@Getter
@Entity
@Table(name = "mystery_stage")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private int stageNo;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false, length = 200)
    private String question;

    /** 여럿 고르는지 */
    @Column(nullable = false)
    private boolean multiple;

    /** 함께 낼 증거 수 (0 = 증거 없음) */
    @Column(nullable = false)
    private int evidenceCount;

    /** 맞혔을 때 보고하는 말 */
    @Column(length = 500)
    private String solvedLine;

    public static MysteryStage of(Long caseId, int stageNo, String title, String question, boolean multiple,
                                  int evidenceCount, String solvedLine) {
        MysteryStage s = new MysteryStage();
        s.caseId = caseId;
        s.stageNo = stageNo;
        s.title = title;
        s.question = question;
        s.multiple = multiple;
        s.evidenceCount = evidenceCount;
        s.solvedLine = solvedLine;
        return s;
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 단계 번호) */
    public void update(String title, String question, boolean multiple, int evidenceCount, String solvedLine) {
        this.title = title;
        this.question = question;
        this.multiple = multiple;
        this.evidenceCount = evidenceCount;
        this.solvedLine = solvedLine;
    }
}
