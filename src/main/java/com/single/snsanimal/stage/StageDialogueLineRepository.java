package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StageDialogueLineRepository extends JpaRepository<StageDialogueLine, Long> {

    /** 방의 대본 전체. DialogueScript.from 으로 단계별로 묶는다 */
    @Query("select l from StageDialogueLine l where l.stage.id = :stageId order by l.stepNo, l.seq")
    List<StageDialogueLine> findByStage(@Param("stageId") Long stageId);

    boolean existsByStageId(Long stageId);

    /** 관리자가 대본을 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageDialogueLine l where l.stage.id = :stageId")
    void deleteByStage(@Param("stageId") Long stageId);
}
