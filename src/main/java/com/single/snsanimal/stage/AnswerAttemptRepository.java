package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface AnswerAttemptRepository extends JpaRepository<AnswerAttempt, Long> {

    /** 지금 구간에서 쓴 시도 횟수 (from = 구간 시작 시각). 인덱스 idx_answer_attempt_window 사용 */
    long countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(Long memberId, Long stageId, LocalDateTime from);
}
