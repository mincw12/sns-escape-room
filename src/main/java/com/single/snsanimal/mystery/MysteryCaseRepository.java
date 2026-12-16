package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MysteryCaseRepository extends JpaRepository<MysteryCase, Long> {

    Optional<MysteryCase> findByThemeId(Long themeId);

    List<MysteryCase> findByThemeIdIn(List<Long> themeIds);
}
