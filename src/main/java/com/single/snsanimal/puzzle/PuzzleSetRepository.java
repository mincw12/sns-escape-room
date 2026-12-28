package com.single.snsanimal.puzzle;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PuzzleSetRepository extends JpaRepository<PuzzleSet, Long> {

    Optional<PuzzleSet> findByThemeId(Long themeId);

    @Query(value = "select count(*) from theme where id = ?1 and slug = 'nameless-number'", nativeQuery = true)
    int countNamelessTheme(Long themeId);

    List<PuzzleSet> findByThemeIdIn(Collection<Long> themeIds);
}
