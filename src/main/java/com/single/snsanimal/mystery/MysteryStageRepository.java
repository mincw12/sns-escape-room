package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryStageRepository extends JpaRepository<MysteryStage, Long> {

    List<MysteryStage> findByCaseId(Long caseId);
}
