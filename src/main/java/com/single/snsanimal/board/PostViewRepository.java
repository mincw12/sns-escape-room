package com.single.snsanimal.board;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** 조회 기록 (PostView). 조회수 = 행 수 */
public interface PostViewRepository extends JpaRepository<PostView, Long> {

    /** 조회 기록 추가 (이미 봤으면 아무것도 안 함). 좋아요와 같은 방식 (PostLikeRepository.insertIfAbsent 참고) */
    @Modifying
    @Query(value = """
            INSERT INTO post_view (post_id, member_id, created_at)
            VALUES (:postId, :memberId, :now)
            ON DUPLICATE KEY UPDATE id = id
            """, nativeQuery = true)
    int insertIfAbsent(@Param("postId") Long postId, @Param("memberId") Long memberId,
                       @Param("now") LocalDateTime now);

    long countByPostId(Long postId);

    /** 글별 조회수 (목록 한 페이지 분량을 한 번에) */
    @Query("""
            select v.post.id as postId, count(v) as total from PostView v
            where v.post.id in :postIds
            group by v.post.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
