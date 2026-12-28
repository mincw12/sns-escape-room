package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryCombinationRepository extends JpaRepository<MysteryCombination, Long> {

    List<MysteryCombination> findByCaseId(Long caseId);
}
