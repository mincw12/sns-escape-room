package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StageAnswerRepository extends JpaRepository<StageAnswer, Long> {

    /**
     * 방의 정답 목록 (정규화된 값). 비교는 Java 에서 한다:
     * MySQL 기본 정렬 규칙(utf8mb4_0900_ai_ci)은 악센트를 무시해서 "cafe" = "café" 로 보기 때문
     */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId")
    List<String> findAnswersByStageId(@Param("stageId") Long stageId);

    /** 모든 방의 정답 (전체 게시판 스포 필터용) */
    @Query("select distinct sa.answer from StageAnswer sa")
    List<String> findAllAnswers();

    /** 관리자 등록 시 중복 확인 (DB UNIQUE 와 같은 정렬 규칙으로 비교) */
    boolean existsByStageIdAndAnswer(Long stageId, String answer);

    /** 관리자 등록 결과로 돌려줄 개수 (정답 값 대신) */
    long countByStageId(Long stageId);
}
