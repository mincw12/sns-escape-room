package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryEndingRepository extends JpaRepository<MysteryEnding, Long> {

    List<MysteryEnding> findByCaseId(Long caseId);

    List<MysteryEnding> findByCaseIdIn(java.util.Collection<Long> caseIds);
}
