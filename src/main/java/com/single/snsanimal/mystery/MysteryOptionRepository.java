package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MysteryOptionRepository extends JpaRepository<MysteryOption, Long> {

    List<MysteryOption> findByStageIdIn(Collection<Long> stageIds);
}
