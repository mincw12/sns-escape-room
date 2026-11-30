package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StageRewardRepository extends JpaRepository<StageReward, Long> {

    /** 그 회원의 보관함 = 탈출한 방의 보상 (부, 단계 순) */
    @Query("""
            select r from StageReward r join fetch r.stage s, StageProgress sp
            where sp.stage = s and sp.member.id = :memberId
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.ESCAPED
            order by s.partNo, s.stageNo
            """)
    List<StageReward> findEarned(@Param("memberId") Long memberId);
}
