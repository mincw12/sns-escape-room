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
    /** 맞대 보기 짝 (V28) */
    private final List<MysteryCombination> combinations;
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
        this(mysteryCase, stages, options, evidence, npcs, clues, questions, dialogues, endings, themeSlug, List.of());
    }

    public CaseContent(MysteryCase mysteryCase, List<MysteryStage> stages, List<MysteryOption> options,
                       List<MysteryStageEvidence> evidence, List<MysteryNpc> npcs, List<MysteryClue> clues,
                       List<MysteryQuestion> questions, List<MysteryDialogue> dialogues, List<MysteryEnding> endings,
                       String themeSlug, List<MysteryCombination> combinations) {
        this.combinations = combinations;
        this.themeSlug = themeSlug;
        this.mysteryCase = mysteryCase;
        this.stages = stages.stream().sorted(Comparator.comparingInt(MysteryStage::getStageNo)
                .thenComparingInt(MysteryStage::getSlot)).toList();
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

    /** 한 단계의 칸들 (칸 번호 순). 보통 하나 */
    public List<MysteryStage> slots(int stageNo) {
        return stages.stream().filter(s -> s.getStageNo() == stageNo).toList();
    }

    /** 칸 나눈 지목 단계 (V28). 없으면 empty */
    public Optional<MysteryStage> accusation() {
        return stages.stream().filter(MysteryStage::isAccusation).findFirst();
    }

    public List<MysteryCombination> combinations() {
        return combinations;
    }

    /** 사건 그림 (V30, 데이터 없이). 로더가 채운다 */
    private List<CaseImage> images = List.of();

    public CaseContent withImages(List<CaseImage> images) {
        this.images = images;
        return this;
    }

    public List<CaseImage> images() {
        return images;
    }

    /** 사건의 뮤즈어 그림 (V31). 로더가 채운다 */
    private List<com.single.snsanimal.mystery.dto.MysteryIconResponse> icons = List.of();

    public CaseContent withIcons(List<com.single.snsanimal.mystery.dto.MysteryIconResponse> icons) {
        this.icons = icons;
        return this;
    }

    public List<com.single.snsanimal.mystery.dto.MysteryIconResponse> icons() {
        return icons;
    }

    /** 1대1 대화 방식 사건인지 (V28) */
    public boolean isChatMode() {
        return mysteryCase.isChatMode();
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
