package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExpectedQuestionRepository extends JpaRepository<ExpectedQuestion, Long> {

    @Query("select q from ExpectedQuestion q where q.stage.id = :stageId order by q.seq")
    List<ExpectedQuestion> findByStage(@Param("stageId") Long stageId);

    /** 관리자가 예상 질문표를 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ExpectedQuestion q where q.stage.id = :stageId")
    void deleteByStage(@Param("stageId") Long stageId);
}
