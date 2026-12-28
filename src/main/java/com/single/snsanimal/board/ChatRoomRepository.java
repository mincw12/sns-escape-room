package com.single.snsanimal.board;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 모든 방 (테마 함께). 방 수는 테마 · 단계 수만큼이라 작다 */
    @Query("""
            select r from ChatRoom r join fetch r.theme t
            left join fetch r.stage
            order by t.displayOrder, t.id, r.partNo, case r.kind when com.single.snsanimal.board.ChatRoomKind.STAGE then 0 when com.single.snsanimal.board.ChatRoomKind.PLAYING then 1
                     when com.single.snsanimal.board.ChatRoomKind.CUSTOM then 2 else 3 end, r.id
            """)
    List<ChatRoom> findAllWithTheme();

    @Query("select r from ChatRoom r join fetch r.theme where r.id = :id")
    Optional<ChatRoom> findWithThemeById(@Param("id") Long id);

    @Query("select r from ChatRoom r where r.theme.id = :themeId and r.kind = :kind and r.partNo = :partNo")
    Optional<ChatRoom> findByThemeIdAndKindAndPartNo(@Param("themeId") Long themeId, @Param("kind") ChatRoomKind kind,
                                                     @Param("partNo") int partNo);

    /**
     * 공개된 테마 id (방탈출 = 공개한 부가 있다, 머더 미스터리 = 사건 공개, 퍼즐 = 묶음 공개).
     * 채팅방 화면에서 공개 전 테마는 '준비 중' 으로 안내한다
     */
    @Query("""
            select t.id from EscapeTheme t
            where (t.kind = com.single.snsanimal.escape.ThemeKind.ESCAPE
                   and exists (select 1 from ThemePart p where p.id.themeId = t.id and p.released = true))
               or (t.kind = com.single.snsanimal.escape.ThemeKind.MYSTERY
                   and exists (select 1 from MysteryCase c where c.themeId = t.id and c.released = true))
               or (t.kind = com.single.snsanimal.escape.ThemeKind.PUZZLE
                   and exists (select 1 from PuzzleSet s where s.themeId = t.id and s.released = true))
            """)
    java.util.Set<Long> findReleasedThemeIds();

    /** 방마다 지우지 않은 글 수 [방 id, 글 수] (관리자 채팅방 목록) */
    @Query("select p.room.id, count(p) from Post p where p.room is not null and p.deletedAt is null group by p.room.id")
    List<Object[]> countPostsByRoom();

    /** 그 방의 글 수 (지운 글 포함 — 글이 하나라도 있으면 방을 지울 수 없다) */
    @Query("select count(p) from Post p where p.room.id = :roomId")
    long countAllPosts(@Param("roomId") Long roomId);

    /** 그 테마의 퍼즐을 시작했는지 (함께 푸는 방 입장 조건) */
    @Query("""
            select count(pp) > 0 from PuzzlePlay pp, PuzzleSet s
            where s.id = pp.setId and s.themeId = :themeId and pp.memberId = :memberId
            """)
    boolean hasStartedPuzzle(@Param("memberId") Long memberId, @Param("themeId") Long themeId);

    /** 그 테마의 사건을 시작했는지 (함께 푸는 방 입장 조건) */
    @Query("""
            select count(ps) > 0 from PlaySession ps, MysteryCase c
            where c.id = ps.caseId and c.themeId = :themeId and ps.memberId = :memberId
            """)
    boolean hasStartedMystery(@Param("memberId") Long memberId, @Param("themeId") Long themeId);

    /** 그 테마의 퍼즐 묶음을 다 깼는지 (퍼즐 후기 방 입장 조건) */
    @Query("""
            select count(pp) > 0 from PuzzlePlay pp, PuzzleSet s
            where s.id = pp.setId and s.themeId = :themeId
              and pp.memberId = :memberId and pp.clearedAt is not null
            """)
    boolean hasClearedPuzzle(@Param("memberId") Long memberId, @Param("themeId") Long themeId);
}
