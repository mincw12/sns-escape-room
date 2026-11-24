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
     * 단계별 채팅방 피드 (PLAN.md 5-5, 6-2). 보이는 글 =
     *   스포글(깬 뒤에 쓴 글) 이거나, 작성자가 아직 그 단계를 진행 중이거나, 내 글 (숨김 표시와 함께 본인만)
     * 숨김 여부를 저장하지 않고 작성자의 진행 상태와 조인해서 거른다.
     * 조인 경로 (member_id, stage_id) 는 post 의 복합 FK 와 같고, stage_progress 의 UNIQUE 인덱스를 탄다.
     * hideSpoilers = true 면 스포글을 아예 뺀다 ('스포글 숨기기' 버튼).
     */
    @Query("""
            select p from Post p join fetch p.member
            join StageProgress sp on sp.member = p.member and sp.stage = p.stage
            where p.stage.id = :stageId and p.deletedAt is null
              and (p.spoiler = true
                   or sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS
                   or p.member.id = :viewerId)
              and (:hideSpoilers = false or p.spoiler = false)
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findStageFeed(@Param("stageId") Long stageId, @Param("viewerId") Long viewerId,
                             @Param("hideSpoilers") boolean hideSpoilers, @Param("cursor") Long cursor, Limit limit);

    /** 후기 채팅방 피드. 그 부를 다 깬 사람만 들어오므로 가리지 않는다 */
    @Query("""
            select p from Post p join fetch p.member
            where p.reviewPartNo = :partNo and p.deletedAt is null
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findReviewFeed(@Param("partNo") Integer partNo, @Param("cursor") Long cursor, Limit limit);

    /**
     * 전체 게시판 피드. 위 쿼리에 null 을 넘기면 "= NULL" 이 되어 항상 거짓이므로 따로 둔다.
     * 같은 인덱스 (stage_id, id) 를 탄다.
     */
    @Query("""
            select p from Post p join fetch p.member
            where p.stage is null and p.reviewPartNo is null and p.deletedAt is null
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findAllBoardFeed(@Param("cursor") Long cursor, Limit limit);

    /** 지워지지 않은 글 (작성자 함께). 숨김 여부는 BoardAccessPolicy.isVisible 로 따로 확인한다 */
    @Query("select p from Post p join fetch p.member where p.id = :id and p.deletedAt is null")
    Optional<Post> findActiveById(@Param("id") Long id);
}
