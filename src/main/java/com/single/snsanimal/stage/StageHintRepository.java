package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StageHintRepository extends JpaRepository<StageHint, Long> {

    /** 방의 힌트 전체 (여는 순서) */
    @Query("select h.text from StageHint h where h.stage.id = :stageId order by h.seq")
    List<String> findTexts(@Param("stageId") Long stageId);

    /** 관리자가 힌트를 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageHint h where h.stage.id = :stageId")
    void deleteByStage(@Param("stageId") Long stageId);
}
