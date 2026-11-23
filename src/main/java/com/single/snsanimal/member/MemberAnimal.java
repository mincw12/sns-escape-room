package com.single.snsanimal.member;

import com.single.snsanimal.animal.Animal;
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

import java.time.LocalDateTime;

/**
 * 회원이 보유한 동물. unlock_step 0 = 메인(테스트로 선택), 1 이상 = 해금한 서브 동물.
 * 한 번 해금하면 경험치가 떨어져도 회수하지 않는다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAnimal {

    public static final int MAIN_STEP = 0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "animal_id", nullable = false, updatable = false)
    private Animal animal;

    @Column(nullable = false, updatable = false)
    private int unlockStep;

    @Column(nullable = false, updatable = false)
    private LocalDateTime unlockedAt;

    private MemberAnimal(Member member, Animal animal, int unlockStep, LocalDateTime unlockedAt) {
        this.member = member;
        this.animal = animal;
        this.unlockStep = unlockStep;
        this.unlockedAt = unlockedAt;
    }

    /** 메인 동물 (step 0). 성향 테스트 폐기로 지금은 만드는 곳이 없다 → 단계 진행 테이블로 교체 예정 */
    public static MemberAnimal main(Member member, Animal animal, LocalDateTime now) {
        return new MemberAnimal(member, animal, MAIN_STEP, now);
    }
}
