package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface PuzzlePlayRepository extends JpaRepository<PuzzlePlay, Long> {

    Optional<PuzzlePlay> findBySetIdAndMemberId(Long setId, Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PuzzlePlay> findLockedBySetIdAndMemberId(Long setId, Long memberId);
}
