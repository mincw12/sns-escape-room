package com.single.snsanimal.board;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpoilerWordRepository extends JpaRepository<SpoilerWord, Long> {

    /** (테마, 부)의 낱말 — 넣은 순서대로 (내용 내려받기 · 함께 푸는 방 필터) */
    @Query("select w.word from SpoilerWord w where w.themeId = :themeId and w.partNo = :partNo order by w.id")
    List<String> findWords(@Param("themeId") Long themeId, @Param("partNo") int partNo);

    /** 테마의 모든 부의 낱말 (관리자 방 필터) */
    @Query("select distinct w.word from SpoilerWord w where w.themeId = :themeId")
    List<String> findThemeWords(@Param("themeId") Long themeId);

    /** 모든 테마의 낱말 (전체 게시판 필터) */
    @Query("select distinct w.word from SpoilerWord w")
    List<String> findAllWords();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SpoilerWord w where w.themeId = :themeId and w.partNo = :partNo")
    int deleteWords(@Param("themeId") Long themeId, @Param("partNo") int partNo);
}
