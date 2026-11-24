package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TurtleSoupQuestionRepository extends JpaRepository<TurtleSoupQuestion, Long> {

    /** 내가 이 방에서 한 질문 (오래된 순) */
    List<TurtleSoupQuestion> findByMemberIdAndStageIdOrderByIdAsc(Long memberId, Long stageId);
}
