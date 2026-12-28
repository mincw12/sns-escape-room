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

    /** 칸 번호 (V28). 같은 단계 번호의 여러 줄 = 한 번에 내는 칸 나눈 지목. 보통 1 */
    @Column(nullable = false)
    private int slot = 1;

    /** 이 단서를 얻어야 지목할 수 있다 (V28, 칸 나눈 지목). 없으면 늘 열림 */
    private Long openClueId;

    /** 서울 날짜로 하루 몇 번 지목할 수 있는지 (V28). NULL = 6-5 방식 (마지막 지목은 한 번에 엔딩) */
    private Integer dailyAttempts;

    /** 칸 나눈 지목의 설정 (V28). 같은 단계의 모든 칸에 같은 값을 둔다 */
    public MysteryStage asSlot(int slot, Long openClueId, Integer dailyAttempts) {
        this.slot = slot;
        this.openClueId = openClueId;
        this.dailyAttempts = dailyAttempts;
        return this;
    }

    /** 칸 나눈 지목인지 (하루 횟수가 있으면 그렇다) */
    public boolean isAccusation() {
        return dailyAttempts != null;
    }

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
