package com.single.snsanimal.mystery;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 사건 하나의 내용 전부 (DB 에서 한 번에 읽는다). 판정 · 화면 만들기에 쓰는 찾아보기를 모아 둔다 */
public final class CaseContent {

    private final MysteryCase mysteryCase;
    private final List<MysteryStage> stages;
    private final Map<Long, List<MysteryOption>> optionsByStage;
    private final Map<Long, List<Long>> evidenceByStage;
    private final List<MysteryNpc> npcs;
    private final Map<Long, MysteryNpc> npcById;
    private final List<MysteryClue> clues;
    private final Map<Long, MysteryClue> clueById;
    private final List<MysteryQuestion> questions;
    private final Map<Long, MysteryQuestion> questionById;
    private final List<MysteryDialogue> dialogues;
    private final Map<Long, MysteryDialogue> dialogueById;
    private final List<MysteryEnding> endings;
    /** 테마 주소용 이름 (표지 이미지). 모르면 null */
    private final String themeSlug;

    public CaseContent(MysteryCase mysteryCase, List<MysteryStage> stages, List<MysteryOption> options,
                       List<MysteryStageEvidence> evidence, List<MysteryNpc> npcs, List<MysteryClue> clues,
                       List<MysteryQuestion> questions, List<MysteryDialogue> dialogues, List<MysteryEnding> endings) {
        this(mysteryCase, stages, options, evidence, npcs, clues, questions, dialogues, endings, null);
    }

    public CaseContent(MysteryCase mysteryCase, List<MysteryStage> stages, List<MysteryOption> options,
                       List<MysteryStageEvidence> evidence, List<MysteryNpc> npcs, List<MysteryClue> clues,
                       List<MysteryQuestion> questions, List<MysteryDialogue> dialogues, List<MysteryEnding> endings,
                       String themeSlug) {
        this.themeSlug = themeSlug;
        this.mysteryCase = mysteryCase;
        this.stages = stages.stream().sorted(Comparator.comparingInt(MysteryStage::getStageNo)).toList();
        this.optionsByStage = options.stream()
                .sorted(Comparator.comparingInt(MysteryOption::getSeq))
                .collect(Collectors.groupingBy(MysteryOption::getStageId));
        this.evidenceByStage = evidence.stream().collect(Collectors.groupingBy(MysteryStageEvidence::getStageId,
                Collectors.mapping(MysteryStageEvidence::getClueId, Collectors.toList())));
        this.npcs = npcs.stream().sorted(Comparator.comparingInt(MysteryNpc::getSeq)).toList();
        this.npcById = byId(npcs, MysteryNpc::getId);
        this.clues = clues.stream().sorted(Comparator.comparingInt(MysteryClue::getSeq)).toList();
        this.clueById = byId(clues, MysteryClue::getId);
        this.questions = questions.stream().sorted(Comparator.comparingInt(MysteryQuestion::getSeq)).toList();
        this.questionById = byId(questions, MysteryQuestion::getId);
        this.dialogues = dialogues;
        this.dialogueById = byId(dialogues, MysteryDialogue::getId);
        this.endings = endings;
    }

    private static <T> Map<Long, T> byId(List<T> rows, Function<T, Long> id) {
        return rows.stream().filter(r -> id.apply(r) != null)
                .collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }

    public MysteryCase mysteryCase() {
        return mysteryCase;
    }

    public String themeSlug() {
        return themeSlug;
    }

    public List<MysteryStage> stages() {
        return stages;
    }

    public boolean isReady() {
        return !stages.isEmpty();
    }

    public Optional<MysteryStage> stage(int stageNo) {
        return stages.stream().filter(s -> s.getStageNo() == stageNo).findFirst();
    }

    /** 범인 지목 단계 = 가장 큰 번호 */
    public int lastStageNo() {
        return stages.isEmpty() ? 0 : stages.get(stages.size() - 1).getStageNo();
    }

    public List<MysteryOption> options(MysteryStage stage) {
        return optionsByStage.getOrDefault(stage.getId(), List.of());
    }

    public List<Long> acceptedEvidence(MysteryStage stage) {
        return evidenceByStage.getOrDefault(stage.getId(), List.of());
    }

    public List<MysteryNpc> npcs() {
        return npcs;
    }

    public Optional<MysteryNpc> npc(Long id) {
        return Optional.ofNullable(id == null ? null : npcById.get(id));
    }

    public List<MysteryClue> clues() {
        return clues;
    }

    public Optional<MysteryClue> clue(Long id) {
        return Optional.ofNullable(id == null ? null : clueById.get(id));
    }

    public List<MysteryQuestion> questions() {
        return questions;
    }

    public Optional<MysteryQuestion> question(Long id) {
        return Optional.ofNullable(id == null ? null : questionById.get(id));
    }

    public Optional<MysteryDialogue> dialogue(Long id) {
        return Optional.ofNullable(id == null ? null : dialogueById.get(id));
    }

    public List<MysteryDialogue> dialogues() {
        return dialogues;
    }

    public List<MysteryEnding> endings() {
        return endings;
    }
}
