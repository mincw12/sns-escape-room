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

    /** 단계별 채팅방에 들어갈 수 있는지 = 그 단계에 들어간 적이 있다 (진행 중이든 깼든). 튜토리얼에는 채팅방이 없다 */
    @Query("""
            select count(sp) > 0 from StageProgress sp
            where sp.member.id = :memberId and sp.stage.id = :stageId
              and sp.stage.stageType <> com.single.snsanimal.stage.StageType.TUTORIAL
            """)
    boolean hasEnteredStageRoom(@Param("memberId") Long memberId, @Param("stageId") Long stageId);

    /** 그 부를 다 깼는지 = 부의 마지막 단계를 탈출했다 (후기 채팅방 입장 조건, PLAN.md 6-2) */
    @Query("""
            select count(sp) > 0 from StageProgress sp
            where sp.member.id = :memberId
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.ESCAPED
              and sp.stage.partNo = :partNo
              and sp.stage.stageNo = (select max(s.stageNo) from Stage s where s.partNo = :partNo)
            """)
    boolean hasClearedPart(@Param("memberId") Long memberId, @Param("partNo") int partNo);

    /** 내 진행 기록 전부 (부, 단계 순). 1부 채팅방 목록용 */
    @Query("""
            select sp from StageProgress sp join fetch sp.stage s
            where sp.member.id = :memberId
            order by s.partNo, s.stageNo
            """)
    List<StageProgress> findAllWithStageByMemberId(@Param("memberId") Long memberId);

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

    // ---------- 관리자 통계 (PLAN.md 4장) ----------
    // 관리자 체험용 그림자 계정(@preview.local, AdminPreviewService)은 통계에서 뺀다

    /** 단계별 지금 푸는 중인 사람 수 (탈퇴 제외). id = 단계 id */
    @Query("""
            select sp.stage.id as id, count(sp) as total from StageProgress sp
            where sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
              and sp.member.status = com.single.snsanimal.member.MemberStatus.ACTIVE
              and sp.member.email not like '%@preview.local'
            group by sp.stage.id
            """)
    List<StageStatRow> countInProgressByStage();

    /** 단계별 탈출한 사람 수와 들어와서 탈출하기까지 평균 초. id = 단계 id, extra = 평균 초 */
    @Query(nativeQuery = true, value = """
            SELECT sp.stage_id AS id, COUNT(*) AS total,
                   AVG(TIMESTAMPDIFF(SECOND, sp.started_at, sp.escaped_at)) AS extra
            FROM stage_progress sp JOIN member m ON m.id = sp.member_id
            WHERE sp.status = 'ESCAPED' AND m.email NOT LIKE '%@preview.local' GROUP BY sp.stage_id
            """)
    List<StageStatRow.WithExtra> escapeStatsByStage();

    /** 부별 다 깬 사람 수 (부의 마지막 단계를 탈출). id = 부 번호 */
    @Query("""
            select s.partNo as id, count(distinct sp.member.id) as total
            from StageProgress sp join sp.stage s
            where sp.status = com.single.snsanimal.stage.StageProgressStatus.ESCAPED
              and s.stageNo = (select max(s2.stageNo) from Stage s2 where s2.partNo = s.partNo)
              and sp.member.email not like '%@preview.local'
            group by s.partNo
            """)
    List<StageStatRow> countClearedByPart();

    /** 여러 회원의 진행 기록 전부 (글·댓글 작성자의 지금 단계 표시용. 작성자마다 조회하면 N+1) */
    @Query("select sp from StageProgress sp join fetch sp.stage where sp.member.id in :memberIds")
    List<StageProgress> findAllWithStageByMemberIds(@Param("memberIds") Collection<Long> memberIds);

    /** 이 회원이 그 부에서 탈출한 방 수 (업적 진행도: 반환점 · 1부 클리어) */
    @Query("""
            select count(sp) from StageProgress sp
            where sp.member.id = :memberId and sp.stage.partNo = :partNo
              and sp.status = com.single.snsanimal.stage.StageProgressStatus.ESCAPED
            """)
    long countEscapedInPart(@Param("memberId") Long memberId, @Param("partNo") int partNo);
}
