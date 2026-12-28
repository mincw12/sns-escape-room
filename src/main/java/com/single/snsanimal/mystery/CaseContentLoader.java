package com.single.snsanimal.mystery;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 사건 내용을 표마다 한 번씩 읽어 CaseContent 로 묶는다 (사건 하나는 수백 줄 이하라 행동마다 읽어도 된다) */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CaseContentLoader {

    private final MysteryStageRepository stageRepository;
    private final MysteryOptionRepository optionRepository;
    private final MysteryStageEvidenceRepository stageEvidenceRepository;
    private final MysteryNpcRepository npcRepository;
    private final MysteryClueRepository clueRepository;
    private final MysteryQuestionRepository questionRepository;
    private final MysteryDialogueRepository dialogueRepository;
    private final MysteryEndingRepository endingRepository;
    private final MysteryCaseRepository caseRepository;
    private final MysteryCombinationRepository combinationRepository;

    public CaseContent load(MysteryCase mysteryCase) {
        Long caseId = mysteryCase.getId();
        List<MysteryStage> stages = stageRepository.findByCaseId(caseId);
        List<Long> stageIds = stages.stream().map(MysteryStage::getId).toList();
        List<MysteryNpc> npcs = npcRepository.findByCaseId(caseId);
        List<Long> npcIds = npcs.stream().map(MysteryNpc::getId).toList();
        return new CaseContent(mysteryCase, stages,
                stageIds.isEmpty() ? List.of() : optionRepository.findByStageIdIn(stageIds),
                stageIds.isEmpty() ? List.of() : stageEvidenceRepository.findByStageIds(stageIds),
                npcs,
                clueRepository.findByCaseId(caseId),
                questionRepository.findByCaseId(caseId),
                npcIds.isEmpty() ? List.of() : dialogueRepository.findByNpcIdIn(npcIds),
                endingRepository.findByCaseId(caseId),
                mysteryCase.getThemeId() == null ? null : caseRepository.findThemeSlug(mysteryCase.getThemeId()).orElse(null),
                combinationRepository.findByCaseId(caseId));
    }
}
