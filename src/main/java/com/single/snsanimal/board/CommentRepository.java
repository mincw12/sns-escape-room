package com.single.snsanimal.board;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 댓글. 방 게시판 글의 댓글은 글과 같은 규칙으로 숨긴다: 댓글 작성자가 그 방을 탈출했으면 보이지 않는다.
 * (전체 게시판 글의 댓글은 항상 보인다)
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** 댓글 목록 (오래된 순, 커서 = 이전 페이지 마지막 댓글 id). 탈출한 사람의 댓글은 제외 */
    @Query("""
            select c from Comment c join fetch c.member join c.post p
            where p.id = :postId and c.deletedAt is null
              and (:cursor is null or c.id > :cursor)
              and (p.stage is null or exists (
                    select 1 from StageProgress sp
                    where sp.member = c.member and sp.stage = p.stage
                      and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS))
            order by c.id asc
            """)
    List<Comment> findPage(@Param("postId") Long postId, @Param("cursor") Long cursor, Limit limit);

    @Query("select c from Comment c join fetch c.post where c.id = :id and c.deletedAt is null")
    Optional<Comment> findActiveById(@Param("id") Long id);

    /** 글별 댓글 수: 피드 한 페이지의 글들을 쿼리 한 번으로 (글마다 세면 N+1). 숨긴 댓글은 세지 않는다 */
    @Query("""
            select p.id as postId, count(c) as total from Comment c join c.post p
            where p.id in :postIds and c.deletedAt is null
              and (p.stage is null or exists (
                    select 1 from StageProgress sp
                    where sp.member = c.member and sp.stage = p.stage
                      and sp.status = com.single.snsanimal.stage.StageProgressStatus.IN_PROGRESS))
            group by p.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
