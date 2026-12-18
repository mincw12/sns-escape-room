package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PuzzleSetRepository extends JpaRepository<PuzzleSet, Long> {

    Optional<PuzzleSet> findByThemeId(Long themeId);

    List<PuzzleSet> findByThemeIdIn(Collection<Long> themeIds);
}
