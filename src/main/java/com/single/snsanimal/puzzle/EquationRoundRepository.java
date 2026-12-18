package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EquationRoundRepository extends JpaRepository<EquationRound, Long> {

    /** 이 진행의 문제들 (나온 순서) — 마지막 것이 지금 문제, 나온 문제는 다시 내지 않는다 */
    List<EquationRound> findByPlayIdOrderByIdAsc(Long playId);
}
