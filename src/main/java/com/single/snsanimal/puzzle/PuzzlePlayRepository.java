package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PuzzlePlayRepository extends JpaRepository<PuzzlePlay, Long> {

    Optional<PuzzlePlay> findBySetIdAndMemberId(Long setId, Long memberId);
}
