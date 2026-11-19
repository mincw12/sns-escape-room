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
}
