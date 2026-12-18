package com.single.snsanimal.board;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 댓글. 단계 채팅방 글의 댓글은 글과 같은 규칙으로 숨긴다:
 * 진행 중에 단 댓글(spoiler = false)은 작성자가 그 단계를 깨면 다른 사람에게 보이지 않는다 (본인에게는 보인다).
 * 깬 뒤에 단 댓글(spoiler = true)은 보이되, 화면이 못 깬 사람에게 가린다. 다른 게시판 글의 댓글은 항상 보인다.
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    /**
     * 댓글 목록 (오래된 순, 커서 = 이전 페이지 마지막 댓글 id).
     * hideSpoilers = true 면 스포 댓글(깬 뒤에 단 댓글)을 아예 뺀다 ('스포글 숨기기' 버튼, PLAN.md 6-2)
     */
    @Query("""
            select c from Comment c join fetch c.member join c.post p left join p.room r
            where p.id = :postId and c.deletedAt is null
              and (:cursor is null or c.id > :cursor)
              and (r.stage is null or c.spoiler = true or c.member.id = :viewerId or exists (
                    select 1 from StageProgress sp
                    where sp.member = c.member and sp.stage = r.stage
                      and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS))
              and (:hideSpoilers = false or c.spoiler = false)
            order by c.id asc
            """)
    List<Comment> findPage(@Param("postId") Long postId, @Param("viewerId") Long viewerId,
                           @Param("hideSpoilers") boolean hideSpoilers, @Param("cursor") Long cursor, Limit limit);

    @Query("select c from Comment c join fetch c.post where c.id = :id and c.deletedAt is null")
    Optional<Comment> findActiveById(@Param("id") Long id);

    /** 관리자: 글의 지워지지 않은 댓글 전부 (숨김 댓글 포함, 오래된 순) */
    @Query("select c from Comment c join fetch c.member where c.post.id = :postId and c.deletedAt is null order by c.id asc")
    List<Comment> findAllActiveByPostId(@Param("postId") Long postId);

    /** 오늘 단 댓글 수 (통계, 지운 댓글 포함) */
    long countByCreatedAtGreaterThanEqual(java.time.LocalDateTime from);

    /** 이 회원이 단 댓글 중 지우지 않은 것 (업적: 수다쟁이) */
    long countByMemberIdAndDeletedAtIsNull(Long memberId);

    /**
     * 글별 댓글 수: 피드 한 페이지의 글들을 쿼리 한 번으로 (글마다 세면 N+1).
     * 댓글 목록(findPage)과 같은 조건으로 센다: 남에게 숨긴 댓글은 빼되 내 댓글은 세고, 스포글 숨기기면 스포 댓글을 뺀다
     */
    @Query("""
            select p.id as postId, count(c) as total from Comment c join c.post p left join p.room r
            where p.id in :postIds and c.deletedAt is null
              and (r.stage is null or c.spoiler = true or c.member.id = :viewerId or exists (
                    select 1 from StageProgress sp
                    where sp.member = c.member and sp.stage = r.stage
                      and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS))
              and (:hideSpoilers = false or c.spoiler = false)
            group by p.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds, @Param("viewerId") Long viewerId,
                                   @Param("hideSpoilers") boolean hideSpoilers);
}
