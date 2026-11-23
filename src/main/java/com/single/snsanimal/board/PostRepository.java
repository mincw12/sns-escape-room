package com.single.snsanimal.board;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * 피드 (최신순, 커서 방식).
     * cursor = 이전 페이지 마지막 글 id. "id < cursor" 로 이어 읽으므로
     * OFFSET 처럼 앞 페이지를 매번 다시 세지 않고, 새 글이 올라와도 중복·누락이 없다.
     */
    @Query("""
            select p from Post p join fetch p.member
            where p.animal.id = :animalId and p.deletedAt is null
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findFeed(@Param("animalId") Long animalId, @Param("cursor") Long cursor, Limit limit);

    /**
     * 전체 게시판 피드 (animal_id IS NULL). 위 쿼리에 animalId = null 을 넘기면
     * "animal_id = NULL" 이 되어 항상 거짓이므로 따로 둔다. 같은 인덱스 (animal_id, id) 를 탄다.
     */
    @Query("""
            select p from Post p join fetch p.member
            where p.animal is null and p.deletedAt is null
              and (:cursor is null or p.id < :cursor)
            order by p.id desc
            """)
    List<Post> findAllBoardFeed(@Param("cursor") Long cursor, Limit limit);

    /** 지워지지 않은 글 (작성자 함께) */
    @Query("select p from Post p join fetch p.member where p.id = :id and p.deletedAt is null")
    Optional<Post> findActiveById(@Param("id") Long id);
}
