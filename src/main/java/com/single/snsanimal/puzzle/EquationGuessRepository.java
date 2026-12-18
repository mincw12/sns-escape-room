package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EquationGuessRepository extends JpaRepository<EquationGuess, Long> {

    List<EquationGuess> findByRoundIdOrderByIdAsc(Long roundId);
}
