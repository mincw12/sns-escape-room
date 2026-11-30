package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방의 정답 표기. 정규화(AnswerNormalizer)한 값으로 저장한다.
 * - filterOnly = false: 정답. 제출값이 이것과 같으면 탈출한다
 * - filterOnly = true : 스포 규칙 필터에만 쓰는 단어 (PLAN.md 7-1). 이걸 내도 정답이 아니다
 * 공개 저장소에 올리지 않도록 시드가 아니라 관리자 API 로 등록한다 (PLAN.md 5-2).
 * 이 값은 어떤 API 응답에도 담지 않는다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    /** 빈칸 정답이면 몇 번째 빈칸의 허용 표현인지 (1 부터). 0 = 문장 전체 정답 또는 필터 전용 단어 */
    @Column(nullable = false, updatable = false)
    private int blankNo;

    @Column(nullable = false, length = 100, updatable = false)
    private String answer;

    @Column(nullable = false, updatable = false)
    private boolean filterOnly;

    private StageAnswer(Stage stage, int blankNo, String normalizedAnswer, boolean filterOnly) {
        this.stage = stage;
        this.blankNo = blankNo;
        this.answer = normalizedAnswer;
        this.filterOnly = filterOnly;
    }

    private StageAnswer(Stage stage, String normalizedAnswer, boolean filterOnly) {
        this(stage, 0, normalizedAnswer, filterOnly);
    }

    /**
     * 빈칸 정답의 허용 표현. 흔한 말(여행객, 물 …)이 많아서 스포 필터에는 쓰지 않는다.
     * @param blankNo 1 부터
     */
    public static StageAnswer blank(Stage stage, int blankNo, String normalizedAnswer) {
        return new StageAnswer(stage, blankNo, normalizedAnswer, false);
    }

    /** 정답. normalizedAnswer 는 AnswerNormalizer 를 거친 값 */
    public static StageAnswer of(Stage stage, String normalizedAnswer) {
        return new StageAnswer(stage, normalizedAnswer, false);
    }

    /** @param filterOnly true 면 스포 필터 전용 단어 (정답 판정에 안 씀) */
    public static StageAnswer of(Stage stage, String normalizedAnswer, boolean filterOnly) {
        return new StageAnswer(stage, normalizedAnswer, filterOnly);
    }
}
