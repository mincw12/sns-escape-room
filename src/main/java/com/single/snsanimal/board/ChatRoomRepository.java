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
            order by t.displayOrder, t.id, r.partNo, case when r.kind = com.single.snsanimal.board.ChatRoomKind.STAGE then 0 else 1 end, r.id
            """)
    List<ChatRoom> findAllWithTheme();

    @Query("select r from ChatRoom r join fetch r.theme where r.id = :id")
    Optional<ChatRoom> findWithThemeById(@Param("id") Long id);

    @Query("select r from ChatRoom r where r.theme.id = :themeId and r.kind = :kind and r.partNo = :partNo")
    Optional<ChatRoom> findByThemeIdAndKindAndPartNo(@Param("themeId") Long themeId, @Param("kind") ChatRoomKind kind,
                                                     @Param("partNo") int partNo);

    /** 그 테마의 퍼즐 묶음을 다 깼는지 (퍼즐 후기 방 입장 조건) */
    @Query("""
            select count(pp) > 0 from PuzzlePlay pp, PuzzleSet s
            where s.id = pp.setId and s.themeId = :themeId
              and pp.memberId = :memberId and pp.clearedAt is not null
            """)
    boolean hasClearedPuzzle(@Param("memberId") Long memberId, @Param("themeId") Long themeId);
}
