package com.single.snsanimal.member;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberProfileRepository extends JpaRepository<MemberProfile, Long> {

    /**
     * 경험치 원자적 증감. 엔티티를 읽어서 더하면 동시 요청 시 한쪽 지급분이 사라지므로 DB에서 바로 더한다.
     * exp_history 저장과 반드시 같은 트랜잭션에서 호출할 것.
     */
    @Modifying(clearAutomatically = true)
    @Query("update MemberProfile p set p.exp = p.exp + :amount where p.memberId = :memberId")
    int addExp(@Param("memberId") Long memberId, @Param("amount") int amount);
}
