package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryClueRepository extends JpaRepository<MysteryClue, Long> {

    List<MysteryClue> findByCaseId(Long caseId);
}
