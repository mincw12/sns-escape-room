package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TurtleSoupQuestionRepository extends JpaRepository<TurtleSoupQuestion, Long> {

    /** 오늘 이 단계에서 한 질문 수 (from = 오늘 0시). 하루 30번 제한 (PLAN.md 5-6). 인덱스 (member_id, stage_id, id) 의 앞부분을 탄다 */
    long countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(Long memberId, Long stageId, LocalDateTime from);

    /** 모든 방에서 한 질문 수 (업적: 질문왕) */
    long countByMemberId(Long memberId);

    /** 내가 이 방에서 한 질문 (오래된 순) */
    List<TurtleSoupQuestion> findByMemberIdAndStageIdOrderByIdAsc(Long memberId, Long stageId);
}
