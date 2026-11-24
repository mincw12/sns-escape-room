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
 * 방의 정답 (한 방에 여러 표기 허용). 정규화(공백 제거·소문자)한 값으로 저장한다.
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

    @Column(nullable = false, length = 100, updatable = false)
    private String answer;

    private StageAnswer(Stage stage, String normalizedAnswer) {
        this.stage = stage;
        this.answer = normalizedAnswer;
    }

    /** normalizedAnswer 는 AnswerNormalizer 를 거친 값 */
    public static StageAnswer of(Stage stage, String normalizedAnswer) {
        return new StageAnswer(stage, normalizedAnswer);
    }
}
