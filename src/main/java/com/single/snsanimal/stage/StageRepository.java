package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StageRepository extends JpaRepository<Stage, Long> {

    /** 가장 처음 방 = 1부 1단계 (가입하면 들어가는 방) */
    Optional<Stage> findFirstByOrderByPartNoAscStageNoAsc();

    /** 같은 부의 다음 방 (탈출할 때). 부의 마지막 방이면 empty — 다음 부로 넘어가는 규칙은 2부를 만들 때 정한다 */
    Optional<Stage> findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(int partNo, int stageNo);

    /** 그 부의 방 수 (업적 진행도: 1부 클리어의 목표) */
    long countByPartNo(int partNo);
}
