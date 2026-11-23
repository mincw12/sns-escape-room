package com.single.snsanimal.board;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** 댓글 목록 (오래된 순, 커서 = 이전 페이지 마지막 댓글 id) */
    @Query("""
            select c from Comment c join fetch c.member
            where c.post.id = :postId and c.deletedAt is null
              and (:cursor is null or c.id > :cursor)
            order by c.id asc
            """)
    List<Comment> findPage(@Param("postId") Long postId, @Param("cursor") Long cursor, Limit limit);

    @Query("select c from Comment c join fetch c.post where c.id = :id and c.deletedAt is null")
    Optional<Comment> findActiveById(@Param("id") Long id);

    /** 글별 댓글 수: 피드 한 페이지의 글들을 쿼리 한 번으로 (글마다 세면 N+1) */
    @Query("""
            select c.post.id as postId, count(c) as total from Comment c
            where c.post.id in :postIds and c.deletedAt is null
            group by c.post.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
