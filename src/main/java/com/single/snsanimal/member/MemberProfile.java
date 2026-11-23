package com.single.snsanimal.member;

import com.single.snsanimal.animal.Animal;
import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 게임 정보 (메인 동물, 경험치, 자기소개). 성향 테스트 폐기로 지금은 만드는 곳이 없다 → 단계 진행 구조로 교체 예정.
 * PK = member_id (@MapsId 로 Member 의 id 를 그대로 사용, 1:1).
 *
 * 저장 순서: MemberAnimal(step 0) 먼저 → MemberProfile
 * (DB 복합 FK: 메인 동물은 member_animal 에 있는 동물이어야 함)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberProfile extends BaseTimeEntity {

    @Id
    private Long memberId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    /** 메인 동물은 변경 불가 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "main_animal_id", nullable = false, updatable = false)
    private Animal mainAnimal;

    /**
     * 경험치 합계(캐시). 원본은 exp_history.
     * 엔티티로는 절대 쓰지 않는다 (insertable/updatable = false):
     * - INSERT 시 DB 기본값 0
     * - 증감은 MemberProfileRepository.addExp() 원자적 UPDATE 로만
     * 이걸 안 막으면 bio 수정 같은 다른 변경 때 JPA가 읽어 둔 옛 exp 값으로 덮어써서 지급분이 사라질 수 있다.
     */
    @Column(nullable = false, insertable = false, updatable = false)
    private int exp;

    /** 가입 폼에서는 받지 않음. 프로필 수정으로만 입력 */
    @Column(length = 100)
    private String bio;

    private MemberProfile(Member member, Animal mainAnimal) {
        this.member = member;
        this.mainAnimal = mainAnimal;
    }

    public static MemberProfile create(Member member, Animal mainAnimal) {
        return new MemberProfile(member, mainAnimal);
    }
}
