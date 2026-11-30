package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StageWordRepository extends JpaRepository<StageWord, Long> {

    @Query("select w from StageWord w where w.stage.id = :stageId order by w.seq")
    List<StageWord> findByStage(@Param("stageId") Long stageId);

    /** 관리자가 단어를 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageWord w where w.stage.id = :stageId")
    void deleteByStage(@Param("stageId") Long stageId);
}
