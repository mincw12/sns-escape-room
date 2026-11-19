package com.single.snsanimal.animaltest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TestQuestionThemeRepository extends JpaRepository<TestQuestionTheme, TestQuestionTheme.Pk> {

    /** 점수 계산용: 출제된 문항들의 조건(테마·방향)을 한 번에 */
    @Query("select t from TestQuestionTheme t join fetch t.theme where t.question.id in :questionIds")
    List<TestQuestionTheme> findAllWithThemeByQuestionIds(@Param("questionIds") Collection<Long> questionIds);
}
