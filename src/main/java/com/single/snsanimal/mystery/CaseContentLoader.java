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
    private final MysteryImageRepository imageRepository;
    private final tools.jackson.databind.json.JsonMapper jsonMapper;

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
                combinationRepository.findByCaseId(caseId))
                .withImages(imageRepository.findMetaByCaseId(caseId).stream()
                        .map(m -> new CaseImage(m.id(), m.imageKey(), m.reveal(), m.clueKey(), m.alt(), overlays(m.overlays())))
                        .toList())
                .withIcons(icons(mysteryCase.getIcons()));
    }

    /** 사건의 뮤즈어 그림 (JSON [{id, svg}]). 허용한 도형이 아닌 그림은 뺀다 (넣을 때 검사하므로 생기지 않는다) */
    private java.util.List<com.single.snsanimal.mystery.dto.MysteryIconResponse> icons(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return java.util.Arrays.stream(jsonMapper.readValue(json, com.single.snsanimal.mystery.dto.MysteryIconResponse[].class))
                    .filter(i -> MuseTokens.ICON_ID.matcher(i.getId()).matches() && MuseTokens.isSafeSvg(i.getSvg()))
                    .toList();
        } catch (tools.jackson.core.JacksonException e) {
            return List.of();
        }
    }

    /** 그림 위에 겹치는 것 (JSON). 읽을 수 없으면 겹치지 않는다 (관리자가 올릴 때 검사하므로 생기지 않는다) */
    private java.util.List<com.single.snsanimal.mystery.dto.MysteryImageOverlay> overlays(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return List.of(jsonMapper.readValue(json, com.single.snsanimal.mystery.dto.MysteryImageOverlay[].class));
        } catch (tools.jackson.core.JacksonException e) {
            return List.of();
        }
    }
}
