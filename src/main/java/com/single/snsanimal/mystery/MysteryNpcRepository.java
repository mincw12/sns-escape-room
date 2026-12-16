package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryNpcRepository extends JpaRepository<MysteryNpc, Long> {

    List<MysteryNpc> findByCaseId(Long caseId);
}
