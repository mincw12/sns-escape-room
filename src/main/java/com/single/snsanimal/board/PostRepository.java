package com.single.snsanimal.board;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 글. 피드는 모두 최신순 커서 방식:
 * cursor = 이전 페이지 마지막 글 id. "id < cursor" 로 이어 읽으므로 OFFSET 처럼 앞 페이지를 매번 다시 세지 않고,
 * 새 글이 올라와도 중복·누락이 없다.
 */
public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * 단계 방 피드 (PLAN.md 5-5, 6-2). 보이는 글 =
     *   스포글(깬 뒤에 쓴 글) 이거나, 작성자가 아직 그 단계를 진행 중이거나, 내 글 (숨김 표시와 함께 본인만)
     * 숨김 여부를 저장하지 않고 작성자의 진행 상태와 조인해서 거른다 (stage_progress 의 UNIQUE (member, stage) 인덱스).
     * hideSpoilers = true 면 스포글을 아예 뺀다 ('스포글 숨기기' 버튼).
     */
    @Query("""
            select p from Post p join fetch p.member
            join StageProgress sp on sp.member = p.member and sp.stage.id = :stageId
            where p.room.id = :roomId and p.deletedAt is null
              and (p.spoiler = true
                   or sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
                   or p.member.id = :viewerId)
              and (:hideSpoilers = false or p.spoiler = false)
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findStageFeed(@Param("roomId") Long roomId, @Param("stageId") Long stageId, @Param("viewerId") Long viewerId,
                             @Param("hideSpoilers") boolean hideSpoilers, @Param("cursor") Long cursor, Limit limit);

    /** 단계 방이 아닌 채팅방 피드 (함께 푸는 방 · 관리자 방 · 후기 방). 가림은 BoardViewAssembler 가 정한다. hideSpoilers = 스포글 빼기 */
    @Query("""
            select p from Post p join fetch p.member
            where p.room.id = :roomId and p.deletedAt is null
              and (:hideSpoilers = false or p.spoiler = false)
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findRoomFeed(@Param("roomId") Long roomId, @Param("hideSpoilers") boolean hideSpoilers,
                            @Param("cursor") Long cursor, Limit limit);

    /**
     * 전체 게시판 피드. 위 쿼리에 null 을 넘기면 "= NULL" 이 되어 항상 거짓이므로 따로 둔다.
     * 같은 인덱스 (room_id, id) 를 탄다.
     */
    @Query("""
            select p from Post p join fetch p.member
            where p.room is null and p.deletedAt is null
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findAllBoardFeed(@Param("cursor") Long cursor, Limit limit);

    /**
     * 전체 게시판 목록 (글 게시판 형식, 번호 페이지). 최신순.
     * 번호 페이지는 "전체 몇 쪽"을 보여 줘야 해서 COUNT 쿼리가 하나 더 든다 (채팅방 피드는 커서라 안 든다).
     * OFFSET 은 뒤쪽 페이지일수록 느려지지만, 전체 게시판 글 수(수천 개 이하)에서는 문제 되지 않는다
     */
    @Query(value = """
            select p from Post p join fetch p.member
            where p.room is null and p.deletedAt is null
            order by p.id desc
            """, countQuery = """
            select count(p) from Post p
            where p.room is null and p.deletedAt is null
            """)
    org.springframework.data.domain.Page<Post> findAllBoardPage(org.springframework.data.domain.Pageable pageable);

    /**
     * 관리자 게시글 목록 (PLAN.md 4장): 지워지지 않은 글 전부 — 숨김 글(진행 중에 쓰고 작성자가 깬 글)도 포함, 최신순.
     * kind = ALL / STAGE / REVIEW / null(전부), memberId = 작성자 (null = 전부),
     * pattern = 본문·제목 검색 (부르는 쪽이 %, _ 를 이스케이프하고 앞뒤에 % 를 붙임, null = 전부)
     */
    @Query(value = """
            select p from Post p join fetch p.member m left join fetch p.room r left join fetch r.theme left join fetch r.stage
            where p.deletedAt is null
              and (:kind is null
                   or (:kind = 'ALL' and p.room is null)
                   or (:kind = 'STAGE' and r.kind = com.single.snsanimal.board.ChatRoomKind.STAGE)
                   or (:kind = 'REVIEW' and r.kind = com.single.snsanimal.board.ChatRoomKind.REVIEW))
              and (:memberId is null or m.id = :memberId)
              and (:pattern is null or p.content like :pattern escape '\\' or p.title like :pattern escape '\\')
            order by p.id desc
            """, countQuery = """
            select count(p) from Post p left join p.room r
            where p.deletedAt is null
              and (:kind is null
                   or (:kind = 'ALL' and p.room is null)
                   or (:kind = 'STAGE' and r.kind = com.single.snsanimal.board.ChatRoomKind.STAGE)
                   or (:kind = 'REVIEW' and r.kind = com.single.snsanimal.board.ChatRoomKind.REVIEW))
              and (:memberId is null or p.member.id = :memberId)
              and (:pattern is null or p.content like :pattern escape '\\' or p.title like :pattern escape '\\')
            """)
    org.springframework.data.domain.Page<Post> findForAdmin(@Param("kind") String kind, @Param("memberId") Long memberId,
                                                           @Param("pattern") String pattern,
                                                           org.springframework.data.domain.Pageable pageable);

    /** 오늘 쓴 글 수 (통계, 지운 글 포함) */
    long countByCreatedAtGreaterThanEqual(java.time.LocalDateTime from);

    /** 지워지지 않은 글 (작성자 함께). 숨김 여부는 BoardAccessPolicy.isVisible 로 따로 확인한다 */
    @Query("select p from Post p join fetch p.member where p.id = :id and p.deletedAt is null")
    Optional<Post> findActiveById(@Param("id") Long id);
}
