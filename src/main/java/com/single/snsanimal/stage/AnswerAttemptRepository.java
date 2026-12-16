package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface AnswerAttemptRepository extends JpaRepository<AnswerAttempt, Long> {

    long countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(Long memberId, Long stageId, LocalDateTime from);

    /** 관리자 통계: 단계별 정답 제출 수와 정답 수. id = 단계 id, extra = 정답 수 (체험용 그림자 계정 제외) */
    @Query("""
            select a.stage.id as id, count(a) as total, sum(case when a.correct = true then 1 else 0 end) as extra
            from AnswerAttempt a where a.member.email not like '%@preview.local' group by a.stage.id
            """)
    List<StageStatRow.WithExtra> countByStage();
}
