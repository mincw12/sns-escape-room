package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StageProgressRepository extends JpaRepository<StageProgress, Long> {

    /** 지금 그 방을 진행 중인지 (게시판 접근 제어, 탈출한 글쓴이의 글 숨김) */
    boolean existsByMemberIdAndStageIdAndStatus(Long memberId, Long stageId, StageProgressStatus status);

    /** 지금 진행 중인 방 (회원당 최대 하나) */
    @Query("""
            select sp from StageProgress sp join fetch sp.stage
            where sp.member.id = :memberId
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
            """)
    Optional<StageProgress> findInProgressWithStage(@Param("memberId") Long memberId);

    /** 여러 회원의 진행 기록 전부 (글·댓글 작성자의 현재 동물 표시용. 작성자마다 조회하면 N+1) */
    @Query("select sp from StageProgress sp join fetch sp.stage where sp.member.id in :memberIds")
    List<StageProgress> findAllWithStageByMemberIds(@Param("memberIds") Collection<Long> memberIds);
}
