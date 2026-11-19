package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.TestTheme;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** 문항에 붙은 조건 1~3개. 조건 개수는 문항별 행 수로 계산한다 (따로 저장하지 않음) */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestQuestionTheme {

    @EmbeddedId
    private Pk id;

    @MapsId("questionId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    private TestQuestion question;

    @MapsId("themeId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "theme_id")
    private TestTheme theme;

    /** 이 문항에 "그렇다"면 점수가 가는 방향. +1 또는 -1 */
    @Column(nullable = false)
    private int direction;

    /** 복합 PK (question_id, theme_id) */
    @Getter
    @Embeddable
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Pk implements Serializable {
        private Long questionId;
        private Long themeId;
    }
}
