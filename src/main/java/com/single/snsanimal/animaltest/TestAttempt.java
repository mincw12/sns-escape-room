package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.Animal;
import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.member.Member;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 테스트 응시 1회.
 * 흐름: 생성(모드·출제) → 답변 제출 시 후보 2마리 저장 → 선택 시 chosen 저장
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestAttempt extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private TestMode mode;

    /** 답변 제출 전 NULL */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "first_animal_id")
    private Animal firstAnimal;

    /** 답변 제출 전 NULL */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "second_animal_id")
    private Animal secondAnimal;

    /** 선택 전 NULL */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chosen_animal_id")
    private Animal chosenAnimal;

    /** true 인 응시만 메인 동물을 결정한다. false = 가입 후 "재미로 다시 해보기" */
    @Column(name = "is_signup", nullable = false, updatable = false)
    private boolean signup;

    private TestAttempt(Member member, TestMode mode, boolean signup) {
        this.member = member;
        this.mode = mode;
        this.signup = signup;
    }

    public static TestAttempt start(Member member, TestMode mode, boolean signup) {
        return new TestAttempt(member, mode, signup);
    }

    public boolean isOwnedBy(Long memberId) {
        return member.getId().equals(memberId);
    }

    /** 답변 제출(후보 저장) 여부 */
    public boolean isSubmitted() {
        return firstAnimal != null;
    }

    public boolean isChosen() {
        return chosenAnimal != null;
    }

    /** 답변 제출 후 점수 1·2등 저장 */
    public void recordCandidates(Animal first, Animal second) {
        if (isSubmitted()) {
            throw new IllegalStateException("이미 후보가 정해진 응시입니다: " + id);
        }
        this.firstAnimal = first;
        this.secondAnimal = second;
    }

    public boolean isCandidate(Long animalId) {
        return isSubmitted()
                && (firstAnimal.getId().equals(animalId) || secondAnimal.getId().equals(animalId));
    }

    public void choose(Animal animal) {
        if (!isCandidate(animal.getId()) || isChosen()) {
            throw new IllegalStateException("후보가 아니거나 이미 선택한 응시입니다: " + id);
        }
        this.chosenAnimal = animal;
    }
}
