package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryCaseResponse;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.ClueInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.ClueKind;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.DialogueInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.EndingInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.OptionInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.QuestionInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest.StageInput;
import com.single.snsanimal.admin.dto.AdminMysteryContentResponse;
import com.single.snsanimal.board.ChatRoomService;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.MysteryClue;
import com.single.snsanimal.mystery.MysteryClueRepository;
import com.single.snsanimal.mystery.MysteryDialogue;
import com.single.snsanimal.mystery.MysteryDialogueRepository;
import com.single.snsanimal.mystery.MysteryEnding;
import com.single.snsanimal.mystery.MysteryEndingRepository;
import com.single.snsanimal.mystery.MysteryNpc;
import com.single.snsanimal.mystery.MysteryNpcRepository;
import com.single.snsanimal.mystery.MysteryOption;
import com.single.snsanimal.mystery.MysteryOptionRepository;
import com.single.snsanimal.mystery.MysteryQuestion;
import com.single.snsanimal.mystery.MysteryQuestionRepository;
import com.single.snsanimal.mystery.MysteryStage;
import com.single.snsanimal.mystery.MysteryStageEvidence;
import com.single.snsanimal.mystery.MysteryStageEvidenceRepository;
import com.single.snsanimal.mystery.MysteryStageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 머더 미스터리 사건 내용 넣기 · 공개 (PLAN.md 6-5 ③). 사건 하나 = JSON 한 덩어리 (AdminMysteryContentRequest).
 * - 넣기: 형식을 모두 검사한 뒤 (ADMIN_020, 무엇이 틀렸는지 메시지로) 옛 내용을 지우고 새로 넣는다.
 *   그 사건의 플레이 기록(판 · 행동)도 지운다 — 행동 기록이 옛 인물 · 단서 번호를 가리키기 때문.
 *   공개 중인 사건은 바꿀 수 없다 (ADMIN_021): 플레이어의 판이 사라지므로 먼저 비공개로 돌린다
 * - 준비 정도: 개수만 (정답 · 대사 값은 읽지 않는다)
 */
@Service
@RequiredArgsConstructor
public class AdminMysteryService implements ContentHandler {

    private final EscapeThemeRepository themeRepository;
    private final MysteryCaseRepository caseRepository;
    private final MysteryStageRepository stageRepository;
    private final MysteryOptionRepository optionRepository;
    private final MysteryStageEvidenceRepository stageEvidenceRepository;
    private final MysteryNpcRepository npcRepository;
    private final MysteryClueRepository clueRepository;
    private final MysteryQuestionRepository questionRepository;
    private final MysteryDialogueRepository dialogueRepository;
    private final MysteryEndingRepository endingRepository;
    private final JdbcTemplate jdbc;
    private final ChatRoomService chatRoomService;
    private final ContentJson contentJson;

    // ---------------------------------------------------------------- 콘텐츠 처리기 (PLAN.md 6-7)

    @Override
    public ContentTarget target() {
        return ContentTarget.MYSTERY;
    }

    /** 머더 미스터리 테마인지 확인하고 그 id (콘텐츠의 대상 = 테마) */
    @Override
    @Transactional(readOnly = true)
    public Long themeId(Long themeId) {
        theme(themeId);
        return themeId;
    }

    @Override
    @Transactional(readOnly = true)
    public String export(Long themeId) {
        MysteryCase c = caseRepository.findByThemeId(themeId).orElse(null);
        return c == null ? null : contentJson.write(content(c));
    }

    @Override
    public Result apply(Long themeId, String json) {
        AdminMysteryContentResponse result = replace(themeId, contentJson.read(json, AdminMysteryContentRequest.class));
        AdminMysteryCaseResponse m = result.getMystery();
        return new Result("단계 %d · 인물 %d · 단서 %d · 질문 %d · 대화 %d · 엔딩 %d".formatted(m.getStages(), m.getNpcs(),
                m.getClues(), m.getQuestions(), m.getDialogues(), m.getEndings()), result.getDeletedPlays());
    }

    // ---------------------------------------------------------------- 넣기

    /**
     * 사건 내용을 보낸 것으로 맞춘다. 사건은 저절로 '준비 중'(비공개)이 된다.
     * 같은 key(인물 · 단서 · 질문 · 고를 것)와 같은 단계 번호의 행은 고쳐서 판 기록을 살리고, 사라진 것을 가리키는 판만 지운다.
     * deletedPlays = 그렇게 처음부터가 된 판 수
     */
    @Transactional
    public AdminMysteryContentResponse replace(Long themeId, AdminMysteryContentRequest request) {
        theme(themeId);
        validate(request);

        MysteryCase mysteryCase = caseRepository.findByThemeIdIn(List.of(themeId)).stream().findFirst().orElse(null);
        int resetPlays = 0;
        if (mysteryCase == null) {
            mysteryCase = caseRepository.save(MysteryCase.of(themeId, request.getTitle().strip(), request.getIntro().strip(),
                    request.getReporterName().strip(), request.getNothingLine().strip(), false));
            chatRoomService.ensureThemeRooms(themeId); // 함께 푸는 방 · 후기 방 (V24 · V26)
        } else {
            mysteryCase.setReleased(false);
            mysteryCase.updateInfo(request.getTitle().strip(), request.getIntro().strip(),
                    request.getReporterName().strip(), request.getNothingLine().strip());
        }
        resetPlays = sync(mysteryCase.getId(), request);
        return new AdminMysteryContentResponse(readiness(List.of(themeId)).get(themeId), resetPlays);
    }

    private EscapeTheme theme(Long themeId) {
        EscapeTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
        if (theme.getKind() != ThemeKind.MYSTERY) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "머더 미스터리 테마가 아닙니다.");
        }
        return theme;
    }

    /** 공개 · 비공개. 공개하려면 단계가 하나 이상 있어야 한다 */
    @Transactional
    public AdminMysteryCaseResponse release(Long caseId, boolean released) {
        MysteryCase mysteryCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        if (released && stageRepository.findByCaseId(caseId).isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_MYSTERY, "추리 단계가 없는 사건은 공개할 수 없습니다.");
        }
        mysteryCase.setReleased(released);
        caseRepository.flush();
        return readiness(List.of(mysteryCase.getThemeId())).get(mysteryCase.getThemeId());
    }

    /**
     * 검사를 마친 내용으로 사건을 맞춘다 (새 사건이면 모두 새로). 순서:
     * 1) 인물 · 단서 · 질문 · 단계 · 고를 것: 같은 key(단계는 번호)는 고치고 없으면 새로
     * 2) 대화(인물 · 대상 · 열리는 단계) · 엔딩(종류 · 지목한 사람)도 같은 것끼리 고친다
     * 3) 사라진 것을 가리키는 판을 지운다 → 4) 사라진 내용 행을 지운다 (외래 키 순서)
     * @return 지운 판 수
     */
    private int sync(Long caseId, AdminMysteryContentRequest r) {
        // 1) 인물
        Map<String, MysteryNpc> oldNpcs = byKey(npcRepository.findByCaseId(caseId), MysteryNpc::getContentKey);
        Map<String, Long> npcIds = new HashMap<>();
        int seq = 0;
        for (var n : r.getNpcs()) {
            ++seq;
            MysteryNpc npc = oldNpcs.remove(n.getKey());
            if (npc == null) {
                npc = npcRepository.save(MysteryNpc.of(caseId, seq, n.getName().strip(), blankToNull(n.getRole()),
                        n.getDefaultLine().strip()).withKey(n.getKey()));
            } else {
                npc.update(seq, n.getName().strip(), blankToNull(n.getRole()), n.getDefaultLine().strip());
            }
            npcIds.put(n.getKey(), npc.getId());
        }

        // 단서
        Map<String, MysteryClue> oldClues = byKey(clueRepository.findByCaseId(caseId), MysteryClue::getContentKey);
        Map<String, Long> clueIds = new HashMap<>();
        seq = 0;
        for (ClueInput c : list(r.getClues())) {
            String name = c.getName().strip();
            String body = c.getBody().strip();
            MysteryClue fresh = switch (c.getKind()) {
                case INITIAL -> MysteryClue.initial(caseId, ++seq, name, body);
                case FOUND -> MysteryClue.found(caseId, ++seq, name, body, c.getLocation().strip(),
                        blankToNull(c.getReportLine()), stageOr1(c.getOpensAtStage()));
                case STATEMENT -> MysteryClue.statement(caseId, ++seq, name, body);
            };
            MysteryClue clue = oldClues.remove(c.getKey());
            if (clue == null) {
                clue = clueRepository.save(fresh.withKey(c.getKey()));
            } else {
                clue.update(seq, fresh);
            }
            clueIds.put(c.getKey(), clue.getId());
        }

        // 질문
        Map<String, MysteryQuestion> oldQuestions = byKey(questionRepository.findByCaseId(caseId), MysteryQuestion::getContentKey);
        Map<String, Long> questionIds = new HashMap<>();
        seq = 0;
        for (QuestionInput q : list(r.getQuestions())) {
            ++seq;
            List<String> keywords = q.getKeywords().stream().map(String::strip).distinct().toList();
            MysteryQuestion question = oldQuestions.remove(q.getKey());
            if (question == null) {
                question = questionRepository.save(MysteryQuestion.of(caseId, seq, q.getText().strip(),
                        stageOr1(q.getOpensAtStage()), keywords).withKey(q.getKey()));
            } else {
                question.update(seq, q.getText().strip(), stageOr1(q.getOpensAtStage()), keywords);
            }
            questionIds.put(q.getKey(), question.getId());
        }

        // 단계 · 고를 것 (고를 것은 같은 단계 안에서만 이어진다)
        List<MysteryStage> stages = stageRepository.findByCaseId(caseId);
        Map<Integer, MysteryStage> oldStages = new HashMap<>();
        stages.forEach(s -> oldStages.put(s.getStageNo(), s));
        Map<String, MysteryOption> oldOptions = byKey(stages.isEmpty() ? List.of()
                : optionRepository.findByStageIdIn(stages.stream().map(MysteryStage::getId).toList()), MysteryOption::getContentKey);
        Map<String, Long> optionIds = new HashMap<>();
        List<Long> keptStageIds = new ArrayList<>();
        Map<Long, List<String>> evidenceByStage = new HashMap<>();
        int stageNo = 0;
        for (StageInput s : r.getStages()) {
            ++stageNo;
            int evidenceCount = s.getEvidenceCount() == null ? 0 : s.getEvidenceCount();
            MysteryStage stage = oldStages.remove(stageNo);
            if (stage == null) {
                stage = stageRepository.save(MysteryStage.of(caseId, stageNo, s.getTitle().strip(), s.getQuestion().strip(),
                        Boolean.TRUE.equals(s.getMultiple()), evidenceCount, blankToNull(s.getSolvedLine())));
            } else {
                stage.update(s.getTitle().strip(), s.getQuestion().strip(), Boolean.TRUE.equals(s.getMultiple()),
                        evidenceCount, blankToNull(s.getSolvedLine()));
            }
            keptStageIds.add(stage.getId());
            int optionSeq = 0;
            for (OptionInput o : s.getOptions()) {
                ++optionSeq;
                MysteryOption option = oldOptions.get(o.getKey());
                if (option != null && option.getStageId().equals(stage.getId())) {
                    oldOptions.remove(o.getKey());
                    option.update(optionSeq, o.getLabel().strip(), Boolean.TRUE.equals(o.getCorrect()));
                } else {
                    option = optionRepository.save(MysteryOption.of(stage.getId(), optionSeq, o.getLabel().strip(),
                            Boolean.TRUE.equals(o.getCorrect())).withKey(o.getKey()));
                }
                optionIds.put(o.getKey(), option.getId());
            }
            evidenceByStage.put(stage.getId(), new ArrayList<>(new LinkedHashSet<>(list(s.getEvidence()))));
        }

        // 2) 대화: (인물, 질문 · 증거, 열리는 단계) 가 같으면 같은 말
        List<MysteryDialogue> oldDialogueList = new ArrayList<>();
        Set<Long> allNpcIds = new HashSet<>(npcIds.values());
        oldNpcs.values().forEach(n -> allNpcIds.add(n.getId()));
        if (!allNpcIds.isEmpty()) {
            oldDialogueList.addAll(dialogueRepository.findByNpcIdIn(allNpcIds));
        }
        Map<String, java.util.ArrayDeque<MysteryDialogue>> oldDialogues = new HashMap<>();
        oldDialogueList.forEach(d -> oldDialogues.computeIfAbsent(dialogueKey(d.getNpcId(), d.getQuestionId(), d.getClueId(),
                d.getOpensAtStage()), k -> new java.util.ArrayDeque<>()).add(d));
        for (DialogueInput d : list(r.getDialogues())) {
            Long npcId = npcIds.get(d.getNpc());
            Long questionId = d.getQuestion() == null ? null : questionIds.get(d.getQuestion());
            Long clueId = d.getClue() == null ? null : clueIds.get(d.getClue());
            int opens = stageOr1(d.getOpensAtStage());
            Long noteClueId = d.getNoteClue() == null ? null : clueIds.get(d.getNoteClue());
            var same = oldDialogues.get(dialogueKey(npcId, questionId, clueId, opens));
            MysteryDialogue dialogue = same == null ? null : same.poll();
            if (dialogue != null) {
                dialogue.update(d.getLine().strip(), noteClueId);
            } else {
                dialogueRepository.save(questionId != null
                        ? MysteryDialogue.toQuestion(npcId, questionId, opens, d.getLine().strip(), noteClueId)
                        : MysteryDialogue.toClue(npcId, clueId, opens, d.getLine().strip()));
            }
        }
        List<MysteryDialogue> removedDialogues = oldDialogues.values().stream().flatMap(java.util.Collection::stream).toList();

        // 엔딩: (종류, 지목한 사람) 이 같으면 같은 엔딩
        Map<String, java.util.ArrayDeque<MysteryEnding>> oldEndings = new HashMap<>();
        endingRepository.findByCaseId(caseId).forEach(e -> oldEndings.computeIfAbsent(e.getKind() + ":" + e.getOptionId(),
                k -> new java.util.ArrayDeque<>()).add(e));
        for (EndingInput e : list(r.getEndings())) {
            Long optionId = e.getOption() == null ? null : optionIds.get(e.getOption());
            var same = oldEndings.get(e.getKind() + ":" + optionId);
            MysteryEnding ending = same == null ? null : same.poll();
            if (ending != null) {
                ending.update(e.getTitle().strip(), e.getBody().strip());
            } else {
                endingRepository.save(MysteryEnding.of(caseId, e.getKind(), optionId, e.getTitle().strip(), e.getBody().strip()));
            }
        }
        List<MysteryEnding> removedEndings = oldEndings.values().stream().flatMap(java.util.Collection::stream).toList();
        stageRepository.flush();

        // 3) 사라진 것을 가리키는 판을 지운다
        Removed removed = new Removed(
                ids(oldNpcs.values().stream().map(MysteryNpc::getId)),
                ids(oldClues.values().stream().map(MysteryClue::getId)),
                ids(oldQuestions.values().stream().map(MysteryQuestion::getId)),
                ids(oldOptions.values().stream().map(MysteryOption::getId)),
                ids(removedDialogues.stream().map(MysteryDialogue::getId)),
                ids(removedEndings.stream().map(MysteryEnding::getId)),
                r.getStages().size());
        int resetPlays = resetSessions(caseId, removed);

        // 4) 증거 인정 단서는 통째로 다시, 사라진 내용 행은 외래 키 순서대로 지운다
        jdbc.update("DELETE e FROM mystery_stage_evidence e JOIN mystery_stage s ON s.id = e.stage_id WHERE s.case_id = ?", caseId);
        dialogueRepository.deleteAll(removedDialogues);
        endingRepository.deleteAll(removedEndings);
        optionRepository.deleteAll(oldOptions.values());
        stageRepository.deleteAll(oldStages.values());
        questionRepository.deleteAll(oldQuestions.values());
        clueRepository.deleteAll(oldClues.values());
        npcRepository.deleteAll(oldNpcs.values());
        stageRepository.flush();
        evidenceByStage.forEach((stageId, clueKeys) -> clueKeys.forEach(
                key -> stageEvidenceRepository.save(MysteryStageEvidence.of(stageId, clueIds.get(key)))));
        stageRepository.flush(); // 같은 트랜잭션에서 이어 읽는 준비 정도(JDBC) 전에 DB 로
        return resetPlays;
    }

    /** 내용에서 사라진 행 id 들 (이것을 가리키는 판은 이어 할 수 없다) + 새 단계 수 */
    private record Removed(Set<Long> npcs, Set<Long> clues, Set<Long> questions, Set<Long> options,
                           Set<Long> dialogues, Set<Long> endings, int stageCount) {
        boolean isEmpty() {
            return npcs.isEmpty() && clues.isEmpty() && questions.isEmpty() && options.isEmpty()
                    && dialogues.isEmpty() && endings.isEmpty();
        }
    }

    /**
     * 사라진 내용을 가리키는 판을 지운다 (행동 기록 → 판). 기록의 인물 · 질문 · 단서 · 대화 · 얻은 단서, 추리 답의
     * 고를 것('o:') · 단서('c:'), 판의 엔딩, 지금 단계가 새 단계 수를 넘는지를 본다. 지운 판 수
     */
    private int resetSessions(Long caseId, Removed removed) {
        Set<Long> reset = new HashSet<>();
        jdbc.query("SELECT id, current_stage, start_stage, ending_id FROM play_session WHERE case_id = ?", rs -> {
            long endingId = rs.getLong("ending_id");
            boolean endingGone = !rs.wasNull() && removed.endings().contains(endingId);
            if (endingGone || rs.getInt("current_stage") > removed.stageCount() || rs.getInt("start_stage") > removed.stageCount()) {
                reset.add(rs.getLong("id"));
            }
        }, caseId);
        if (!removed.isEmpty()) {
            jdbc.query("""
                    SELECT e.session_id, e.npc_id, e.question_id, e.clue_id, e.dialogue_id, e.gained_clue_id, e.answer
                    FROM session_event e JOIN play_session s ON s.id = e.session_id WHERE s.case_id = ?
                    """, rs -> {
                if (hits(removed.npcs(), rs.getObject("npc_id")) || hits(removed.questions(), rs.getObject("question_id"))
                        || hits(removed.clues(), rs.getObject("clue_id")) || hits(removed.clues(), rs.getObject("gained_clue_id"))
                        || hits(removed.dialogues(), rs.getObject("dialogue_id"))
                        || answerHits(rs.getString("answer"), removed)) {
                    reset.add(rs.getLong("session_id"));
                }
            }, caseId);
        }
        if (reset.isEmpty()) {
            return 0;
        }
        String in = String.join(",", reset.stream().map(id -> "?").toList());
        jdbc.update("DELETE FROM session_event WHERE session_id IN (" + in + ")", reset.toArray());
        return jdbc.update("DELETE FROM play_session WHERE id IN (" + in + ")", reset.toArray());
    }

    private static boolean hits(Set<Long> ids, Object value) {
        return value instanceof Number n && ids.contains(n.longValue());
    }

    /** 추리 답 'o:1,2|c:3|n:10' 에서 사라진 고를 것 · 단서를 가리키는지 (n: 은 같은 판의 수첩 기록이라 보지 않는다) */
    static boolean answerHits(String answer, Removed removed) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        for (String part : answer.split("\\|")) {
            int colon = part.indexOf(':');
            if (colon < 0) continue;
            Set<Long> ids = switch (part.substring(0, colon)) {
                case "o" -> removed.options();
                case "c" -> removed.clues();
                default -> Set.of();
            };
            for (String id : part.substring(colon + 1).split(",")) {
                if (!id.isBlank() && id.strip().chars().allMatch(Character::isDigit) && ids.contains(Long.parseLong(id.strip()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static <T> Map<String, T> byKey(List<T> rows, java.util.function.Function<T, String> key) {
        Map<String, T> map = new HashMap<>();
        rows.forEach(row -> map.put(key.apply(row), row));
        return map;
    }

    private static Set<Long> ids(java.util.stream.Stream<Long> ids) {
        return ids.collect(java.util.stream.Collectors.toSet());
    }

    private static String dialogueKey(Long npcId, Long questionId, Long clueId, int opens) {
        return npcId + "|" + (questionId != null ? "q" + questionId : "c" + clueId) + "|" + opens;
    }

    // ---------------------------------------------------------------- 내려받기

    /** DB 의 사건을 넣을 때의 JSON 모양으로 (key 는 V27 에서 채운 값 또는 넣을 때의 값) */
    private AdminMysteryContentRequest content(MysteryCase c) {
        Long caseId = c.getId();
        List<MysteryNpc> npcs = npcRepository.findByCaseId(caseId).stream()
                .sorted(java.util.Comparator.comparingInt(MysteryNpc::getSeq)).toList();
        List<MysteryClue> clues = clueRepository.findByCaseId(caseId).stream()
                .sorted(java.util.Comparator.comparingInt(MysteryClue::getSeq)).toList();
        List<MysteryQuestion> questions = questionRepository.findByCaseId(caseId).stream()
                .sorted(java.util.Comparator.comparingInt(MysteryQuestion::getSeq)).toList();
        List<MysteryStage> stages = stageRepository.findByCaseId(caseId).stream()
                .sorted(java.util.Comparator.comparingInt(MysteryStage::getStageNo)).toList();
        List<Long> stageIds = stages.stream().map(MysteryStage::getId).toList();
        List<MysteryOption> options = stageIds.isEmpty() ? List.of() : optionRepository.findByStageIdIn(stageIds);
        List<MysteryStageEvidence> evidence = stageIds.isEmpty() ? List.of() : stageEvidenceRepository.findByStageIds(stageIds);
        Map<Long, String> npcKey = new HashMap<>();
        npcs.forEach(n -> npcKey.put(n.getId(), n.getContentKey()));
        Map<Long, String> clueKey = new HashMap<>();
        clues.forEach(l -> clueKey.put(l.getId(), l.getContentKey()));
        Map<Long, String> questionKey = new HashMap<>();
        questions.forEach(q -> questionKey.put(q.getId(), q.getContentKey()));
        Map<Long, String> optionKey = new HashMap<>();
        options.forEach(o -> optionKey.put(o.getId(), o.getContentKey()));

        List<StageInput> stageInputs = stages.stream().map(s -> new StageInput(s.getTitle(), s.getQuestion(), s.isMultiple(),
                s.getEvidenceCount(), s.getSolvedLine(),
                options.stream().filter(o -> o.getStageId().equals(s.getId()))
                        .sorted(java.util.Comparator.comparingInt(MysteryOption::getSeq))
                        .map(o -> new OptionInput(o.getContentKey(), o.getLabel(), o.isCorrect())).toList(),
                evidence.stream().filter(e -> e.getStageId().equals(s.getId()))
                        .map(e -> clueKey.get(e.getClueId())).sorted().toList())).toList();
        List<DialogueInput> dialogues = npcs.isEmpty() ? List.of()
                : dialogueRepository.findByNpcIdIn(npcs.stream().map(MysteryNpc::getId).toList()).stream()
                .sorted(java.util.Comparator.comparing(MysteryDialogue::getId))
                .map(d -> new DialogueInput(npcKey.get(d.getNpcId()), questionKey.get(d.getQuestionId()),
                        clueKey.get(d.getClueId()), d.getOpensAtStage(), d.getLine(), clueKey.get(d.getNoteClueId())))
                .toList();
        List<EndingInput> endings = endingRepository.findByCaseId(caseId).stream()
                .sorted(java.util.Comparator.comparing(MysteryEnding::getId))
                .map(e -> new EndingInput(e.getKind(), optionKey.get(e.getOptionId()), e.getTitle(), e.getBody())).toList();
        return new AdminMysteryContentRequest(c.getTitle(), c.getIntro(), c.getReporterName(), c.getNothingLine(),
                npcs.stream().map(n -> new AdminMysteryContentRequest.NpcInput(n.getContentKey(), n.getName(), n.getRole(),
                        n.getDefaultLine())).toList(),
                clues.stream().map(l -> new ClueInput(l.getContentKey(),
                        l.isInitial() ? ClueKind.INITIAL : l.getLocation() != null ? ClueKind.FOUND : ClueKind.STATEMENT,
                        l.getName(), l.getBody(), l.getLocation(), l.getReportLine(), l.getOpensAtStage())).toList(),
                questions.stream().map(q -> new QuestionInput(q.getContentKey(), q.getText(), q.getOpensAtStage(),
                        List.copyOf(q.getKeywords()))).toList(),
                dialogues, stageInputs, endings);
    }

    // ---------------------------------------------------------------- 검사

    /**
     * 형식 검사 (값의 길이 · 빈칸은 요청 DTO 가 먼저 본다). 처음 찾은 문제 하나를 메시지로 알린다.
     * - key 는 종류마다 겹치지 않는다 (고를 것은 단계를 넘어서도). 가리키는 key 는 있어야 한다
     * - FOUND 단서는 location 이 있고, 다른 단서는 없다. 열리는 단계(opensAtStage)는 1 ~ 단계 수
     * - 질문의 열쇠 낱말은 하나에 20자
     * - 대화는 질문 · 증거 중 하나만. 수첩에 적어 생기는 단서(noteClue)는 질문에 하는 말에만, STATEMENT 단서만
     * - 단계: 정답이 하나 이상 (하나만 고르는 단계는 정확히 하나), 증거로 인정하는 단서 수 ≥ 함께 낼 증거 수
     * - 엔딩의 option 은 마지막 단계의 고를 것
     */
    void validate(AdminMysteryContentRequest r) {
        int stageCount = r.getStages().size();
        Set<String> npcs = keys("인물", r.getNpcs().stream().map(AdminMysteryContentRequest.NpcInput::getKey).toList());
        Map<String, ClueKind> clues = new HashMap<>();
        for (ClueInput c : list(r.getClues())) {
            if (clues.put(c.getKey(), c.getKind()) != null) {
                throw invalid("단서 key '" + c.getKey() + "' 가 겹칩니다.");
            }
            boolean hasLocation = c.getLocation() != null && !c.getLocation().isBlank();
            if ((c.getKind() == ClueKind.FOUND) != hasLocation) {
                throw invalid("단서 '" + c.getKey() + "': 현장에서 찾는 단서(FOUND)만 location 이 있어야 합니다.");
            }
            checkStage("단서 '" + c.getKey() + "'", c.getOpensAtStage(), stageCount);
        }
        Set<String> questions = keys("질문", list(r.getQuestions()).stream().map(QuestionInput::getKey).toList());
        for (QuestionInput q : list(r.getQuestions())) {
            checkStage("질문 '" + q.getKey() + "'", q.getOpensAtStage(), stageCount);
            for (String k : q.getKeywords()) {
                if (k == null || k.isBlank() || k.strip().length() > 20) {
                    throw invalid("질문 '" + q.getKey() + "': 열쇠 낱말은 비울 수 없고 하나에 20자까지입니다.");
                }
            }
        }

        Set<String> options = new HashSet<>();
        Set<String> lastOptions = new HashSet<>();
        for (int i = 0; i < stageCount; i++) {
            StageInput s = r.getStages().get(i);
            String where = (i + 1) + "단계";
            long correct = s.getOptions().stream().filter(o -> Boolean.TRUE.equals(o.getCorrect())).count();
            if (correct == 0 || (!Boolean.TRUE.equals(s.getMultiple()) && correct != 1)) {
                throw invalid(where + ": 정답(correct)은 " + (Boolean.TRUE.equals(s.getMultiple()) ? "하나 이상" : "정확히 하나") + " 있어야 합니다.");
            }
            for (OptionInput o : s.getOptions()) {
                if (!options.add(o.getKey())) {
                    throw invalid("고를 것 key '" + o.getKey() + "' 가 겹칩니다.");
                }
                if (i == stageCount - 1) {
                    lastOptions.add(o.getKey());
                }
            }
            Set<String> evidence = new LinkedHashSet<>(list(s.getEvidence()));
            for (String key : evidence) {
                if (!clues.containsKey(key)) {
                    throw invalid(where + ": 증거 단서 '" + key + "' 가 없습니다.");
                }
            }
            int need = s.getEvidenceCount() == null ? 0 : s.getEvidenceCount();
            if (evidence.size() < need) {
                throw invalid(where + ": 증거로 인정하는 단서(evidence)가 함께 낼 증거 수(" + need + ")보다 적습니다.");
            }
        }

        for (DialogueInput d : list(r.getDialogues())) {
            String where = "대화(" + d.getNpc() + ")";
            if (!npcs.contains(d.getNpc())) {
                throw invalid(where + ": 인물 '" + d.getNpc() + "' 가 없습니다.");
            }
            if ((d.getQuestion() == null) == (d.getClue() == null)) {
                throw invalid(where + ": question 과 clue 중 하나만 적어야 합니다.");
            }
            if (d.getQuestion() != null && !questions.contains(d.getQuestion())) {
                throw invalid(where + ": 질문 '" + d.getQuestion() + "' 가 없습니다.");
            }
            if (d.getClue() != null && !clues.containsKey(d.getClue())) {
                throw invalid(where + ": 단서 '" + d.getClue() + "' 가 없습니다.");
            }
            if (d.getNoteClue() != null) {
                if (d.getQuestion() == null) {
                    throw invalid(where + ": 수첩에 적어 생기는 단서(noteClue)는 질문에 하는 말에만 넣을 수 있습니다.");
                }
                if (clues.get(d.getNoteClue()) != ClueKind.STATEMENT) {
                    throw invalid(where + ": noteClue '" + d.getNoteClue() + "' 는 STATEMENT 단서여야 합니다.");
                }
            }
            checkStage(where, d.getOpensAtStage(), stageCount);
        }

        for (EndingInput e : list(r.getEndings())) {
            if (e.getOption() != null && !lastOptions.contains(e.getOption())) {
                throw invalid("엔딩 '" + e.getTitle() + "': option 은 마지막 단계의 고를 것이어야 합니다.");
            }
        }
    }

    private static Set<String> keys(String what, List<String> keys) {
        Set<String> set = new HashSet<>();
        for (String k : keys) {
            if (!set.add(k)) {
                throw invalid(what + " key '" + k + "' 가 겹칩니다.");
            }
        }
        return set;
    }

    private static void checkStage(String where, Integer opensAtStage, int stageCount) {
        if (opensAtStage != null && opensAtStage > stageCount) {
            throw invalid(where + ": 열리는 단계(opensAtStage)는 1 ~ " + stageCount + " 입니다.");
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_MYSTERY, message);
    }

    // ---------------------------------------------------------------- 준비 정도

    /** 테마 id → 사건 준비 정도 (사건이 없는 테마는 빠진다). 개수만 읽는다 */
    @Transactional(readOnly = true)
    public Map<Long, AdminMysteryCaseResponse> readiness(List<Long> themeIds) {
        Map<Long, AdminMysteryCaseResponse> result = new HashMap<>();
        if (themeIds.isEmpty()) {
            return result;
        }
        String in = String.join(",", themeIds.stream().map(id -> "?").toList());
        jdbc.query("""
                SELECT c.id, c.theme_id, c.title, c.released,
                       (SELECT COUNT(*) FROM mystery_stage s WHERE s.case_id = c.id) AS stages,
                       (SELECT COUNT(*) FROM mystery_npc n WHERE n.case_id = c.id) AS npcs,
                       (SELECT COUNT(*) FROM mystery_clue l WHERE l.case_id = c.id) AS clues,
                       (SELECT COUNT(*) FROM mystery_question q WHERE q.case_id = c.id) AS questions,
                       (SELECT COUNT(*) FROM mystery_dialogue d JOIN mystery_npc n ON n.id = d.npc_id WHERE n.case_id = c.id) AS dialogues,
                       (SELECT COUNT(*) FROM mystery_ending e WHERE e.case_id = c.id) AS endings,
                       (SELECT COUNT(*) FROM play_session p WHERE p.case_id = c.id) AS plays
                FROM mystery_case c WHERE c.theme_id IN (%s)
                """.formatted(in), rs -> {
            result.put(rs.getLong("theme_id"), new AdminMysteryCaseResponse(rs.getLong("id"), rs.getString("title"),
                    rs.getBoolean("released"), rs.getInt("stages"), rs.getInt("npcs"), rs.getInt("clues"),
                    rs.getInt("questions"), rs.getInt("dialogues"), rs.getInt("endings"), rs.getInt("plays")));
        }, themeIds.toArray());
        return result;
    }

    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : new ArrayList<>(values);
    }

    private static int stageOr1(Integer stage) {
        return stage == null ? 1 : stage;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
