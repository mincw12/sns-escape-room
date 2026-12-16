package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MysteryDialogueRepository extends JpaRepository<MysteryDialogue, Long> {

    List<MysteryDialogue> findByNpcIdIn(Collection<Long> npcIds);
}
