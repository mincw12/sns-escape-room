package com.single.snsanimal.stage;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StageProgressRepository extends JpaRepository<StageProgress, Long> {

    /** 지금 그 방을 진행 중인지 (게시판 접근 제어, 탈출한 글쓴이의 글 숨김) */
    boolean existsByMemberIdAndStageIdAndStatus(Long memberId, Long stageId, StageProgressStatus status);

    /** 튜토리얼(1단계)을 깼는지 = SNS(전체 게시판·1부 채팅방)가 열렸는지 (PLAN.md 5-4-1) */
    @Query("""
            select count(sp) > 0 from StageProgress sp
            where sp.member.id = :memberId
              and sp.stage.stageType = com.single.snsanimal.stage.StageType.TUTORIAL
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.ESCAPED
            """)
    boolean hasClearedTutorial(@Param("memberId") Long memberId);

    /** 지금 진행 중인 방 (회원당 최대 하나) */
    @Query("""
            select sp from StageProgress sp join fetch sp.stage
            where sp.member.id = :memberId
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
            """)
    Optional<StageProgress> findInProgressWithStage(@Param("memberId") Long memberId);

    /**
     * 정답 제출용: 진행 중인 방을 잠그고(SELECT ... FOR UPDATE) 가져온다.
     * 같은 회원이 동시에 여러 번 제출해도 차례로 처리돼서 10번을 넘기지 않는다.
     * stage 는 join fetch 하지 않는다: 같이 잠기면 그 방의 다른 회원 제출까지 줄을 서게 된다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select sp from StageProgress sp
            where sp.member.id = :memberId
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
            """)
    Optional<StageProgress> findInProgressForUpdate(@Param("memberId") Long memberId);

    /** 여러 회원의 진행 기록 전부 (글·댓글 작성자의 지금 단계 표시용. 작성자마다 조회하면 N+1) */
    @Query("select sp from StageProgress sp join fetch sp.stage where sp.member.id in :memberIds")
    List<StageProgress> findAllWithStageByMemberIds(@Param("memberIds") Collection<Long> memberIds);
}
