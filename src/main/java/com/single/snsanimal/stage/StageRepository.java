package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StageRepository extends JpaRepository<Stage, Long> {

    /** 1단계 (가입하면 들어가는 방) */
    Optional<Stage> findFirstByOrderByStageNoAsc();

    /** 다음 방 (탈출할 때). 마지막 방이면 empty */
    Optional<Stage> findFirstByStageNoGreaterThanOrderByStageNoAsc(int stageNo);
}
