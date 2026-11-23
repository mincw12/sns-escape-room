package com.single.snsanimal.member;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MemberProfileRepository extends JpaRepository<MemberProfile, Long> {

    /**
     * 경험치 원자적 증감. 엔티티를 읽어서 더하면 동시 요청 시 한쪽 지급분이 사라지므로 DB에서 바로 더한다.
     * exp_history 저장과 반드시 같은 트랜잭션에서 호출할 것.
     */
    @Modifying(clearAutomatically = true)
    @Query("update MemberProfile p set p.exp = p.exp + :amount where p.memberId = :memberId")
    int addExp(@Param("memberId") Long memberId, @Param("amount") int amount);

    @Query("select p from MemberProfile p join fetch p.mainAnimal where p.memberId = :memberId")
    Optional<MemberProfile> findWithAnimalById(@Param("memberId") Long memberId);

    /** 피드·댓글 작성자들의 메인 동물을 한 번에 (작성자마다 조회하면 N+1) */
    @Query("select p from MemberProfile p join fetch p.mainAnimal where p.memberId in :memberIds")
    List<MemberProfile> findAllWithAnimalByIds(@Param("memberIds") Collection<Long> memberIds);

    /** 메인 동물별 인원 (성향 테스트 동점 처리: 인원이 적은 동물 우선). 저장하지 않고 매번 집계한다 */
    @Query("select p.mainAnimal.id as animalId, count(p) as memberCount from MemberProfile p group by p.mainAnimal.id")
    List<AnimalPopulation> countByMainAnimal();

    interface AnimalPopulation {
        Long getAnimalId();

        long getMemberCount();
    }
}
