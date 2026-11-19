package com.single.snsanimal.animaltest;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;

/**
 * 응시별 문항 답변.
 * 출제할 때 agree = null 로 미리 만들어 두고(= 출제된 문항 목록), 답변 제출 시 채운다.
 * 그래서 출제되지 않은 문항에는 답할 수 없다.
 *
 * Persistable 을 구현한 이유: PK(attempt_id, question_id)를 직접 채워서 저장하면 Spring Data 는
 * "id 가 있으니 이미 있는 행" 으로 보고 INSERT 전에 행마다 SELECT 를 한다 (54문항이면 54번).
 * isNew() 로 "새 행" 임을 알려줘서 바로 INSERT 하게 한다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestAnswer implements Persistable<TestAnswer.Pk> {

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

    @Transient
    private boolean isNew = true;

    private TestAnswer(TestAttempt attempt, TestQuestion question) {
        this.id = new Pk(attempt.getId(), question.getId());
        this.attempt = attempt;
        this.question = question;
    }

    /** 출제: 답이 비어 있는 행 */
    public static TestAnswer served(TestAttempt attempt, TestQuestion question) {
        return new TestAnswer(attempt, question);
    }

    public void answer(boolean agree) {
        this.agree = agree;
    }

    public Long getQuestionId() {
        return id.getQuestionId();
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    /** 복합 PK (attempt_id, question_id) */
    @Getter
    @Embeddable
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Pk implements Serializable {
        private Long attemptId;
        private Long questionId;
    }
}
