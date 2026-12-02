package com.single.snsanimal.board;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    long countByPostId(Long postId);

    /**
     * 좋아요 추가 (이미 있으면 아무것도 안 함). 동시에 두 번 눌러도 UNIQUE(post_id, member_id) 충돌을
     * DB가 그 자리에서 무시하므로 예외가 나지 않는다.
     * (JPA save 후 충돌 예외를 catch 하는 방식은 트랜잭션이 rollback-only 로 표시돼서 커밋 때 500 이 난다)
     * @return 1 = 새로 넣음, 0 = 이미 있었음.
     *   INSERT IGNORE 를 쓰는 이유: 예전의 ON DUPLICATE KEY UPDATE id = id 는 MySQL 드라이버 기본 설정(찾은 행 수를 돌려줌)에서
     *   이미 있어도 1 을 돌려줘서 "새로 눌렀는지" 를 알 수 없었다 (InsertIfAbsentQueryTest 로 확인, 2026-12-03).
     *   IGNORE 는 다른 오류(없는 글 id 등)도 경고로 바꾸므로, 부르는 쪽이 글이 있는지 먼저 확인한다 (findAccessiblePost)
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO post_like (post_id, member_id, created_at)
            VALUES (:postId, :memberId, :now)
            """, nativeQuery = true)
    int insertIfAbsent(@Param("postId") Long postId, @Param("memberId") Long memberId,
                       @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from PostLike l where l.post.id = :postId and l.member.id = :memberId")
    int deleteByPostIdAndMemberId(@Param("postId") Long postId, @Param("memberId") Long memberId);

    /** 글별 좋아요 수 (피드 한 페이지 분량을 한 번에) */
    @Query("""
            select l.post.id as postId, count(l) as total from PostLike l
            where l.post.id in :postIds
            group by l.post.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);

    /** 이 중 내가 좋아요한 글 id */
    @Query("select l.post.id from PostLike l where l.member.id = :memberId and l.post.id in :postIds")
    List<Long> findLikedPostIds(@Param("memberId") Long memberId, @Param("postIds") Collection<Long> postIds);

    /**
     * 이 글쓴이가 다른 사람에게 받은 좋아요 수 (지우지 않은 글, 자기가 누른 것은 빼고). 업적: 인기 글쓴이
     */
    @Query("""
            select count(l) from PostLike l
            where l.post.member.id = :authorId and l.post.deletedAt is null and l.member.id <> :authorId
            """)
    long countReceivedByAuthor(@Param("authorId") Long authorId);
}
