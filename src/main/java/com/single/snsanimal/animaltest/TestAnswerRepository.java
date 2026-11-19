package com.single.snsanimal.animaltest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TestAnswerRepository extends JpaRepository<TestAnswer, TestAnswer.Pk> {

    /** 이 응시에 출제된 문항들 (답 포함) */
    @Query("select a from TestAnswer a where a.attempt.id = :attemptId")
    List<TestAnswer> findAllByAttemptId(@Param("attemptId") Long attemptId);
}
