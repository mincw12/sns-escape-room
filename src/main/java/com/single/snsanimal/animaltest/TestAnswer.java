package com.single.snsanimal.animaltest;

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

/**
 * 응시별 문항 답변.
 * 출제할 때 agree = null 로 미리 만들어 두고(= 출제된 문항 목록), 답변 제출 시 채운다.
 * 그래서 출제되지 않은 문항에는 답할 수 없다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestAnswer {

    @EmbeddedId
    private Pk id;

    @MapsId("attemptId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id")
    private TestAttempt attempt;

    @MapsId("questionId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    private TestQuestion question;

    /** 그렇다 true / 아니다 false / 아직 안 답함 null */
    private Boolean agree;

    /** 복합 PK (attempt_id, question_id) */
    @Getter
    @Embeddable
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Pk implements Serializable {
        private Long attemptId;
        private Long questionId;
    }
}
