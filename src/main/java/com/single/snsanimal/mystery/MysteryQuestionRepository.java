package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MysteryQuestionRepository extends JpaRepository<MysteryQuestion, Long> {

    /** 열쇠 낱말은 EAGER 라 질문마다 한 번 더 읽는다 (질문은 수십 개 이하) */
    List<MysteryQuestion> findByCaseId(Long caseId);
}
