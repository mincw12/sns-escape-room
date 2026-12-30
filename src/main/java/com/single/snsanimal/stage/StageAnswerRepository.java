package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 방의 정답 표기. 비교는 Java 에서 한다:
 * MySQL 기본 정렬 규칙(utf8mb4_0900_ai_ci)은 악센트를 무시해서 "cafe" = "café" 로 보기 때문.
 * - 정답 판정: findAcceptedAnswers (문장 전체 정답) / findBlankAnswers (빈칸 정답)
 * - 스포 규칙 필터: findAnswersByStageId / findAllAnswers (문장 전체 정답 + 필터 전용 단어, PLAN.md 7-1).
 *   빈칸 표현은 흔한 말이 많아서 넣지 않는다
 */
public interface StageAnswerRepository extends JpaRepository<StageAnswer, Long> {

    /** 빈칸 하나의 허용 표현 */
    interface BlankAnswer {
        int getBlankNo();

        String getAnswer();
    }

    /** 정답으로 인정하는 표기 (정답 제출 판정용). 필터 전용 단어와 빈칸 표현은 빼고 */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId and sa.filterOnly = false and sa.blankNo = 0")
    List<String> findAcceptedAnswers(@Param("stageId") Long stageId);

    /** 빈칸 정답의 허용 표현 (빈칸 번호와 함께) */
    @Query("select sa.blankNo as blankNo, sa.answer as answer from StageAnswer sa where sa.stage.id = :stageId and sa.blankNo > 0")
    List<BlankAnswer> findBlankAnswers(@Param("stageId") Long stageId);

    /** 방의 모든 표기 (단계별 채팅방 스포 필터용). 정답 + 필터 전용 단어 (빈칸 표현 제외) */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId and sa.blankNo = 0")
    List<String> findAnswersByStageId(@Param("stageId") Long stageId);

    /** 모든 방의 모든 표기 (전체 게시판 스포 필터용, 빈칸 표현 제외) */
    @Query("select distinct sa.answer from StageAnswer sa where sa.blankNo = 0")
    List<String> findAllAnswers();

    /** 테마의 단계 방들의 모든 표기 (함께 푸는 방 · 관리자 방 스포 필터용). partNo = null 이면 테마의 모든 부 */
    @Query("""
            select distinct sa.answer from StageAnswer sa, ChatRoom r
            where r.stage = sa.stage and r.theme.id = :themeId and (:partNo is null or r.partNo = :partNo) and sa.blankNo = 0
            """)
    List<String> findAnswersByTheme(@Param("themeId") Long themeId, @Param("partNo") Integer partNo);

    /** 관리자 등록 시 중복 확인 (DB UNIQUE 와 같은 정렬 규칙으로 비교). 빈칸 표현은 따로 관리한다 */
    @Query("""
            select count(sa) > 0 from StageAnswer sa
            where sa.stage.id = :stageId and sa.blankNo = 0 and sa.filterOnly = :filterOnly and sa.answer = :answer
            """)
    boolean existsAnswer(@Param("stageId") Long stageId, @Param("filterOnly") boolean filterOnly,
                         @Param("answer") String answer);

    /** 관리자 등록 결과로 돌려줄 개수 (값 대신). filterOnly 로 정답 / 필터 전용 단어를 나눠 센다 (빈칸 표현 제외) */
    @Query("select count(sa) from StageAnswer sa where sa.stage.id = :stageId and sa.blankNo = 0 and sa.filterOnly = :filterOnly")
    long countAnswers(@Param("stageId") Long stageId, @Param("filterOnly") boolean filterOnly);

    /** 관리자가 빈칸 정답을 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageAnswer sa where sa.stage.id = :stageId and sa.blankNo > 0")
    void deleteBlankAnswers(@Param("stageId") Long stageId);

    /** 관리자가 단계 콘텐츠를 통째로 넣을 때: 정답 · 필터 전용 단어 (빈칸 표현은 deleteBlankAnswers) */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageAnswer sa where sa.stage.id = :stageId and sa.blankNo = 0")
    void deleteMainAnswers(@Param("stageId") Long stageId);

    /** 스포 필터 전용 단어 (관리자 내려받기) */
    @Query("select sa.answer from StageAnswer sa where sa.stage.id = :stageId and sa.filterOnly = true and sa.blankNo = 0")
    List<String> findFilterWords(@Param("stageId") Long stageId);
}
