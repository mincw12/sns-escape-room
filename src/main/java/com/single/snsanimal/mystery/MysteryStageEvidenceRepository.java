package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MysteryStageEvidenceRepository extends JpaRepository<MysteryStageEvidence, MysteryStageEvidence.Key> {

    @Query("select e from MysteryStageEvidence e where e.id.stageId in :stageIds")
    List<MysteryStageEvidence> findByStageIds(@Param("stageIds") Collection<Long> stageIds);
}
