package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 방의 정답 표기. 비교는 Java 에서 한다:
 * MySQL 기본 정렬 규칙(utf8mb4_0900_ai_ci)은 악센트를 무시해서 "cafe" = "café" 로 보기 때문.
 * - 정답 판정: findAcceptedAnswers (필터 전용 단어 제외)
 * - 스포 규칙 필터: findAnswersByStageId / findAllAnswers (필터 전용 단어 포함, PLAN.md 7-1)
 */
public interface StageAnswerRepository extends JpaRepository<StageAnswer, Long> {

    /** 정답으로 인정하는 표기 (정답 제출 판정용). 필터 전용 단어는 빼고 */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId and sa.filterOnly = false")
    List<String> findAcceptedAnswers(@Param("stageId") Long stageId);

    /** 방의 모든 표기 (단계별 채팅방 스포 필터용). 정답 + 필터 전용 단어 */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId")
    List<String> findAnswersByStageId(@Param("stageId") Long stageId);

    /** 모든 방의 모든 표기 (전체 게시판 스포 필터용) */
    @Query("select distinct sa.answer from StageAnswer sa")
    List<String> findAllAnswers();

    /** 관리자 등록 시 중복 확인 (DB UNIQUE 와 같은 정렬 규칙으로 비교) */
    boolean existsByStageIdAndAnswer(Long stageId, String answer);

    /** 관리자 등록 결과로 돌려줄 개수 (값 대신). filterOnly 로 정답 / 필터 전용 단어를 나눠 센다 */
    long countByStageIdAndFilterOnly(Long stageId, boolean filterOnly);
}
