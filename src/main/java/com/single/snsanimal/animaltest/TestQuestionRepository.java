package com.single.snsanimal.animaltest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, Long> {

    /**
     * 조건 개수가 conditionCount 인 활성 문항 중 limit 개를 무작위로 (설계서 5.2).
     * 조건 개수는 저장하지 않고 test_question_theme 행 수로 계산한다.
     * ORDER BY RAND() 는 전체를 정렬하므로 큰 테이블에는 느리지만, 문항 풀 500개 수준에서는 문제없다.
     */
    @Query(value = """
            SELECT q.id
            FROM test_question q
            JOIN test_question_theme t ON t.question_id = q.id
            WHERE q.active = TRUE
            GROUP BY q.id
            HAVING COUNT(*) = :conditionCount
            ORDER BY RAND()
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findRandomIdsByConditionCount(@Param("conditionCount") int conditionCount, @Param("limit") int limit);
}
