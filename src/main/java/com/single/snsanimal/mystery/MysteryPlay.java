package com.single.snsanimal.mystery;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.dto.MysteryClueResponse;
import com.single.snsanimal.mystery.dto.MysteryEndingResponse;
import com.single.snsanimal.mystery.dto.MysteryEvidenceVerdict;
import com.single.snsanimal.mystery.dto.MysteryPlaceResponse;
import com.single.snsanimal.mystery.dto.MysteryLogEntry;
import com.single.snsanimal.mystery.dto.MysteryNoteResponse;
import com.single.snsanimal.mystery.dto.MysteryNpcResponse;
import com.single.snsanimal.mystery.dto.MysteryOptionResponse;
import com.single.snsanimal.mystery.dto.MysteryQuestionResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import com.single.snsanimal.mystery.dto.MysteryStageResponse;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 머더 미스터리 한 판의 규칙 (PLAN.md 6-5). DB 를 모르고, 사건 내용 + 판 + 지금까지의 행동만으로 판정한다.
 * 행동 메서드는 새 행동(저장 전)을 돌려주고, 추리는 판(단계 · 엔딩)도 바꾼다. 저장은 MysteryService 가 한다.
 *
 * - 현장 보고: 그곳에서 아직 못 찾은 단서 중 지금 단계에 열린 첫 단서 하나. 없으면 '볼 게 없다'
 * - 질문 · 증거: 인물의 그 대상에 대한 말 중 지금 단계 이하에서 가장 늦게 열린 줄. 없으면 인물의 기본 말
 * - 수첩에 적기: 대화 한 줄을 적는다. 그 말에 숨은 단서(noteClueId)가 있으면 그 메모가 증거가 된다 (화면에는 알리지 않는다)
 * - 추리: 고른 것이 정답과 똑같고, 증거가 단계 수만큼 모두 인정하는 단서면 맞음. 틀려도 벌점 없이 다시 낸다.
 *   마지막 단계(범인 지목)는 한 번 내면 끝: 범인 · 증거 맞음 = TRUE, 범인만 맞음 = INSUFFICIENT, 다른 사람 = WRONGFUL
 */
public final class MysteryPlay {

    /** 재도전한 판에서 첫 지목 줄에 보이는 말 */
    static final String RETRY_LINE = "증거가 모자랐어요. 증거를 더 모아 마지막 추리를 한 번 더 하기로 했어요.";

    private final CaseContent content;
    private final PlaySession session;
    private final List<SessionEvent> events;
    /** 오늘 (서울) — 칸 나눈 지목의 남은 횟수를 셀 때. 모르면 null (남은 횟수 = 하루 횟수) */
    private final java.time.LocalDate today;

    public MysteryPlay(CaseContent content, PlaySession session, List<SessionEvent> events) {
        this(content, session, events, null);
    }

    public MysteryPlay(CaseContent content, PlaySession session, List<SessionEvent> events, java.time.LocalDate today) {
        this.content = content;
        this.session = session;
        this.events = new ArrayList<>(events);
        this.today = today;
    }

    /** 칸 하나의 답 (V28): 고른 것과 수첩의 단서 */
    public record SlotAnswer(List<Long> optionIds, List<Long> clueIds) {
        List<Long> options() {
            return optionIds == null ? List.of() : optionIds;
        }

        List<Long> clues() {
            return clueIds == null ? List.of() : clueIds;
        }
    }

    /** 저장한 새 행동을 이 판의 기록에 더한다 (응답을 만들기 전에) */
    public void append(SessionEvent event) {
        events.add(event);
    }

    private int stage() {
        return session.getCurrentStage();
    }

    // ---------------------------------------------------------------- 행동

    public SessionEvent report(String location) {
        session.assertPlaying();
        String place = location == null ? "" : location.strip();
        if (!openLocations().contains(place)) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        Set<Long> visible = visibleClueIds();
        Long found = content.clues().stream()
                .filter(c -> place.equals(c.getLocation()) && c.getOpensAtStage() <= stage() && !visible.contains(c.getId()))
                .findFirst().map(MysteryClue::getId).orElse(null);
        return SessionEvent.report(session.getId(), stage(), place, found);
    }

    /**
     * 질문. 모두에게 보내지는 질문은 고를 수 없다. 1대1 대화 방식(V28)이면 그 인물에게 열린 말이 있는 질문만.
     * 그 말이 주는 단서를 처음 얻으면 행동에 남긴다 (수첩에 바로 보인다)
     */
    public SessionEvent ask(Long npcId, Long questionId) {
        session.assertPlaying();
        MysteryNpc npc = npc(npcId);
        MysteryQuestion question = content.question(questionId)
                .filter(q -> q.getOpensAtStage() <= stage() && !q.isBroadcast())
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
        Set<Long> held = visibleClueIds();
        Optional<MysteryDialogue> said = line(npc, d -> question.getId().equals(d.getQuestionId()), held);
        if (content.isChatMode() && said.isEmpty()) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        return SessionEvent.question(session.getId(), stage(), npc.getId(), question.getId(),
                said.map(MysteryDialogue::getId).orElse(null)).gaining(newClue(said, held));
    }

    /** 말이 주는 단서 중 아직 없는 것 (없으면 null) */
    private static Long newClue(Optional<MysteryDialogue> said, Set<Long> held) {
        return said.map(MysteryDialogue::getGivesClueId).filter(id -> !held.contains(id)).orElse(null);
    }

    /** clueId(수첩의 단서)와 noteId(수첩에 적은 말) 중 하나만 */
    public SessionEvent show(Long npcId, Long clueId, Long noteId) {
        session.assertPlaying();
        MysteryNpc npc = npc(npcId);
        if ((clueId == null) == (noteId == null)) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        Set<Long> held = visibleClueIds();
        Long shown;
        if (clueId != null) {
            if (!held.contains(clueId)) {
                throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
            }
            shown = clueId;
        } else {
            shown = noteEvent(noteId).getGainedClueId(); // 숨은 단서가 없는 메모면 null → 기본 말
        }
        Optional<MysteryDialogue> said = shown == null ? Optional.empty()
                : line(npc, d -> shown.equals(d.getClueId()), held);
        return SessionEvent.evidence(session.getId(), stage(), npc.getId(), clueId, noteId,
                said.map(MysteryDialogue::getId).orElse(null)).gaining(newClue(said, held));
    }

    /**
     * 맞대 보기 (V28): 수첩의 단서 두 개. 정해 둔 짝이면 그 단서(처음이면 행동에 남김)와 한 줄, 아니면 '볼 게 없다'.
     * 벌점 없음. 같은 단서 두 번 · 갖지 않은 단서는 MYSTERY_005
     */
    public SessionEvent compare(Long clueA, Long clueB) {
        session.assertPlaying();
        Set<Long> held = visibleClueIds();
        if (clueA == null || clueB == null || clueA.equals(clueB) || !held.contains(clueA) || !held.contains(clueB)) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        Long gained = combination(clueA, clueB).map(MysteryCombination::getResultClueId)
                .filter(id -> !held.contains(id)).orElse(null);
        return SessionEvent.compare(session.getId(), stage(), Math.min(clueA, clueB), Math.max(clueA, clueB), gained);
    }

    private Optional<MysteryCombination> combination(Long a, Long b) {
        return content.combinations().stream().filter(c -> c.matches(a, b)).findFirst();
    }

    /** 의심 메모 (V28): 정해 둔 단서를 얻은 뒤 한 번. npcId = null 이면 건너뜀. 결과에 영향 없음 */
    public SessionEvent memo(Long npcId) {
        session.assertPlaying();
        if (!memoOpen()) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        return SessionEvent.memo(session.getId(), stage(), npcId == null ? null : npc(npcId).getId());
    }

    private Optional<SessionEvent> memoEvent() {
        return events.stream().filter(e -> e.getKind() == EventKind.MEMO).findFirst();
    }

    private boolean memoOpen() {
        Long trigger = content.mysteryCase().getMemoClueId();
        return trigger != null && memoEvent().isEmpty() && visibleClueIds().contains(trigger);
    }

    /**
     * 칸 나눈 최종 지목 (V28). 칸마다 고른 것 · 증거가 맞으면 그 칸이 맞음. 모두 맞으면 진실 엔딩으로 판을 끝내고,
     * 아니면 맞은 칸 수만 남긴다 (벌점 없음). 여는 단서가 없으면 MYSTERY_010, 오늘(서울) 횟수를 다 쓰면 MYSTERY_011,
     * 칸 수 · 고른 것 · 증거 수가 틀리면 MYSTERY_006
     */
    public SessionEvent accuse(List<SlotAnswer> answers, LocalDateTime now) {
        session.assertPlaying();
        MysteryStage head = content.accusation()
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
        Set<Long> held = visibleClueIds();
        if (head.getOpenClueId() != null && !held.contains(head.getOpenClueId())) {
            throw new BusinessException(ErrorCode.MYSTERY_ACCUSATION_LOCKED);
        }
        java.time.LocalDate day = now.toLocalDate();
        if (usedOn(day) >= head.getDailyAttempts()) {
            throw new BusinessException(ErrorCode.MYSTERY_ACCUSATION_LIMIT);
        }
        List<MysteryStage> slots = content.slots(head.getStageNo());
        if (slots.stream().anyMatch(s -> slotLocked(s, held))) { // 아직 안 열린 칸이 있으면 (V33)
            throw new BusinessException(ErrorCode.MYSTERY_ACCUSATION_LOCKED);
        }
        if (answers == null || answers.size() != slots.size()) {
            throw new BusinessException(ErrorCode.MYSTERY_INVALID_DEDUCTION);
        }
        int score = 0;
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            MysteryStage slot = slots.get(i);
            SlotAnswer a = answers.get(i) == null ? new SlotAnswer(null, null) : answers.get(i);
            Map<Long, MysteryOption> options = content.options(slot).stream()
                    .collect(Collectors.toMap(MysteryOption::getId, Function.identity()));
            Set<Long> chosen = new LinkedHashSet<>(a.options());
            boolean validChoice = chosen.size() == a.options().size() && options.keySet().containsAll(chosen)
                    && (options.isEmpty() ? chosen.isEmpty() : !chosen.isEmpty() && (slot.isMultiple() || chosen.size() == 1));
            boolean validEvidence = a.clues().size() == slot.getEvidenceCount() && held.containsAll(a.clues());
            if (!validChoice || !validEvidence) {
                throw new BusinessException(ErrorCode.MYSTERY_INVALID_DEDUCTION);
            }
            Set<Long> correctOptions = options.values().stream().filter(MysteryOption::isCorrect)
                    .map(MysteryOption::getId).collect(Collectors.toSet());
            List<Long> accepted = content.acceptedEvidence(slot);
            boolean right = chosen.equals(correctOptions)
                    && new HashSet<>(a.clues()).size() == a.clues().size() && accepted.containsAll(a.clues());
            if (right) {
                score++;
            }
            parts.add("o:" + join(chosen) + "|c:" + join(a.clues()));
        }
        boolean correct = score == slots.size();
        if (correct) {
            Long endingId = ending(EndingKind.TRUE, null).map(MysteryEnding::getId).orElse(null);
            session.finish(EndingKind.TRUE, endingId, now);
        }
        return SessionEvent.accusation(session.getId(), head.getStageNo(), String.join(";", parts), score, correct, day);
    }

    /** 그날 낸 칸 나눈 지목 수 */
    private long usedOn(java.time.LocalDate day) {
        return events.stream().filter(e -> e.getKind() == EventKind.DEDUCTION && day.equals(e.getPlayDay())).count();
    }

    /** 히든 문제를 열 수 있는지: 진실 엔딩을 본 판 + 사건에 히든 문제가 있음 */
    private boolean hiddenAvailable() {
        return session.getEndingKind() == EndingKind.TRUE && content.mysteryCase().hasHidden();
    }

    public boolean hiddenOpened() {
        return events.stream().anyMatch(e -> e.getKind() == EventKind.HIDDEN);
    }

    private boolean hiddenSolved() {
        return events.stream().anyMatch(e -> e.getKind() == EventKind.SOLVE && Boolean.TRUE.equals(e.getCorrect()));
    }

    /** 히든 문제 열기 (V28): 진실 엔딩을 본 판에서 한 번. 히든 자료가 수첩에 더해진다. 안 되면 MYSTERY_012 */
    public SessionEvent openHidden() {
        if (!hiddenAvailable() || hiddenOpened()) {
            throw new BusinessException(ErrorCode.MYSTERY_HIDDEN_LOCKED);
        }
        return SessionEvent.hidden(session.getId(), stage());
    }

    /** 히든 문제의 답 (V28): 허용 답과 정규화해서 비교, 횟수 제한 없음. 열기 전이면 MYSTERY_012 */
    public SessionEvent solveHidden(String answer) {
        if (!hiddenAvailable() || !hiddenOpened()) {
            throw new BusinessException(ErrorCode.MYSTERY_HIDDEN_LOCKED);
        }
        String given = com.single.snsanimal.stage.AnswerNormalizer.normalize(answer == null ? "" : answer);
        boolean correct = !given.isEmpty() && content.mysteryCase().getHiddenAnswers().stream()
                .map(com.single.snsanimal.stage.AnswerNormalizer::normalize).anyMatch(given::equals);
        String kept = answer == null ? "" : answer.strip();
        return SessionEvent.solve(session.getId(), stage(), kept.length() > 100 ? kept.substring(0, 100) : kept, correct);
    }

    /** 대화 한 줄(QUESTION · EVIDENCE 행동)을 수첩에 적는다. 같은 줄은 한 번만 */
    public SessionEvent note(Long talkEventId) {
        session.assertPlaying();
        SessionEvent talk = event(talkEventId).filter(SessionEvent::isTalk)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
        if (notedTalkIds().contains(talk.getId())) {
            throw new BusinessException(ErrorCode.MYSTERY_ALREADY_NOTED);
        }
        Long gained = content.dialogue(talk.getDialogueId()).map(MysteryDialogue::getNoteClueId).orElse(null);
        return SessionEvent.note(session.getId(), stage(), talk.getId(), gained);
    }

    /**
     * 지금 단계의 추리. 맞히면 다음 단계로, 마지막 단계면 엔딩으로 판을 끝낸다.
     * 형식이 틀리면 (이 단계에 없는 것을 고름 · 하나만 고르는 단계에 여럿 · 증거 수가 다름 · 갖지 않은 단서) MYSTERY_006
     */
    public SessionEvent deduce(List<Long> optionIds, List<Long> clueIds, List<Long> noteIds, LocalDateTime now) {
        return deduce(optionIds, clueIds, noteIds, null, now);
    }

    /**
     * notePairs: 같은 인물의 적은 말 두 개를 '모순' 으로 묶은 것 (증거 한 칸). 둘 중 하나라도 인정되는 말이면 그 칸이 인정된다.
     * 묶음은 정확히 두 개 · 같은 인물 · 낱개 메모와 겹치지 않아야 한다 (아니면 MYSTERY_006)
     */
    public SessionEvent deduce(List<Long> optionIds, List<Long> clueIds, List<Long> noteIds, List<List<Long>> notePairs,
                               LocalDateTime now) {
        session.assertPlaying();
        MysteryStage stage = content.stage(stage())
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_NOT_READY));
        if (stage.isAccusation()) {
            throw new BusinessException(ErrorCode.MYSTERY_INVALID_DEDUCTION); // 칸 나눈 지목은 accuse 로
        }
        List<Long> clues = clueIds == null ? List.of() : clueIds;
        List<Long> notes = noteIds == null ? List.of() : noteIds;
        List<List<Long>> pairs = notePairs == null ? List.of() : notePairs;

        Map<Long, MysteryOption> stageOptions = content.options(stage).stream()
                .collect(Collectors.toMap(MysteryOption::getId, Function.identity()));
        Set<Long> chosen = new LinkedHashSet<>(optionIds == null ? List.of() : optionIds);
        boolean validChoice = !chosen.isEmpty() && stageOptions.keySet().containsAll(chosen)
                && (stage.isMultiple() || chosen.size() == 1)
                && chosen.size() == (optionIds == null ? 0 : optionIds.size());
        Set<Long> visible = visibleClueIds();
        boolean validEvidence = clues.size() + notes.size() + pairs.size() == stage.getEvidenceCount()
                && visible.containsAll(clues)
                && notes.stream().allMatch(n -> event(n).filter(e -> e.getKind() == EventKind.NOTE).isPresent())
                && validPairs(pairs, notes);
        if (!validChoice || !validEvidence) {
            throw new BusinessException(ErrorCode.MYSTERY_INVALID_DEDUCTION);
        }

        Set<Long> correctOptions = stageOptions.values().stream().filter(MysteryOption::isCorrect)
                .map(MysteryOption::getId).collect(Collectors.toSet());
        boolean choiceCorrect = chosen.equals(correctOptions);
        List<Long> accepted = content.acceptedEvidence(stage);
        List<Long> evidence = new ArrayList<>(clues);
        notes.forEach(n -> evidence.add(noteEvent(n).getGainedClueId()));
        pairs.forEach(p -> evidence.add(pairClue(p, accepted)));
        boolean evidenceCorrect = evidence.stream().allMatch(Objects::nonNull)
                && new HashSet<>(evidence).size() == evidence.size()
                && accepted.containsAll(evidence);

        String answer = "o:" + join(chosen) + "|c:" + join(clues) + "|n:" + join(notes)
                + (pairs.isEmpty() ? "" : "|p:" + pairs.stream().map(p -> p.get(0) + "+" + p.get(1)).collect(Collectors.joining(",")));
        if (stage.getStageNo() < content.lastStageNo()) {
            boolean correct = choiceCorrect && evidenceCorrect;
            if (correct) {
                session.advance();
            }
            return SessionEvent.deduction(session.getId(), stage.getStageNo(), answer, correct);
        }

        EndingKind kind = !choiceCorrect ? EndingKind.WRONGFUL
                : evidenceCorrect ? EndingKind.TRUE : EndingKind.INSUFFICIENT;
        Long accused = chosen.size() == 1 ? chosen.iterator().next() : null;
        Long endingId = ending(kind, accused).map(MysteryEnding::getId).orElse(null);
        session.finish(kind, endingId, now);
        return SessionEvent.deduction(session.getId(), stage.getStageNo(), answer, kind == EndingKind.TRUE);
    }

    /**
     * 증거 부족 엔딩 뒤 마지막 추리 재도전 (한 판에 한 번). 첫 결과는 판에 남고, 모은 단서 · 수첩 · 기록은 그대로 이어 간다.
     * 행동 기록은 더하지 않는다 (교신 기록에서는 첫 지목 줄이 '다시 지목하기로 했다' 로 바뀐다). 안 되면 MYSTERY_008
     */
    public void retry() {
        session.retry();
    }

    /** 묶음마다 두 개 · 서로 다른 메모 · 같은 인물이 한 말 · 다른 묶음이나 낱개 메모와 겹치지 않음 */
    private boolean validPairs(List<List<Long>> pairs, List<Long> singles) {
        Set<Long> used = new HashSet<>(singles);
        for (List<Long> p : pairs) {
            if (p == null || p.size() != 2 || p.get(0) == null || p.get(1) == null || p.get(0).equals(p.get(1))) {
                return false;
            }
            Optional<Long> a = noteSpeaker(p.get(0));
            Optional<Long> b = noteSpeaker(p.get(1));
            if (a.isEmpty() || b.isEmpty() || !a.get().equals(b.get()) || !used.add(p.get(0)) || !used.add(p.get(1))) {
                return false;
            }
        }
        return true;
    }

    /** 메모가 적은 대화의 인물 */
    private Optional<Long> noteSpeaker(Long noteId) {
        return event(noteId).filter(e -> e.getKind() == EventKind.NOTE)
                .flatMap(n -> event(n.getRefEventId())).map(SessionEvent::getNpcId);
    }

    /** 묶음이 증거로 내는 단서: 두 말 중 이 단계가 인정하는 숨은 단서 (없으면 아무 숨은 단서, 그것도 없으면 null) */
    private Long pairClue(List<Long> pair, List<Long> accepted) {
        List<Long> gained = pair.stream().map(id -> noteEvent(id).getGainedClueId()).filter(Objects::nonNull).toList();
        return gained.stream().filter(accepted::contains).findFirst().orElse(gained.isEmpty() ? null : gained.get(0));
    }

    private static String join(java.util.Collection<Long> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** 지목한 사람 전용 엔딩이 있으면 그것, 없으면 그 종류의 기본 엔딩 */
    private Optional<MysteryEnding> ending(EndingKind kind, Long accusedOptionId) {
        List<MysteryEnding> ofKind = content.endings().stream().filter(e -> e.getKind() == kind).toList();
        return ofKind.stream().filter(e -> e.getOptionId() != null && e.getOptionId().equals(accusedOptionId)).findFirst()
                .or(() -> ofKind.stream().filter(e -> e.getOptionId() == null).findFirst());
    }

    // ---------------------------------------------------------------- 지금 가진 것

    private MysteryNpc npc(Long npcId) {
        return content.npc(npcId).orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    /**
     * 이미 물은 질문 중 지금 물으면 마지막과 다른 말이 나오는 것 (1대1 대화 방식). 말 id 로 비교 — 기본 말은 0.
     * 내용을 다시 넣어도 같은 자리의 말은 id 를 살리므로 (AdminMysteryService) 글만 고친 말은 바뀐 것으로 치지 않는다
     */
    private List<Long> changedQuestions(MysteryNpc npc, List<Long> askableIds, Set<Long> held) {
        Map<Long, Long> last = lastLines(npc, EventKind.QUESTION, SessionEvent::getQuestionId);
        return askableIds.stream().filter(last::containsKey)
                .filter(q -> !lineId(line(npc, d -> q.equals(d.getQuestionId()), held)).equals(last.get(q)))
                .toList();
    }

    /** 이미 보여 준 단서 중 지금 보여 주면 마지막과 다른 말이 나오는 것 (적은 말을 보여 준 것은 빼고) */
    private List<Long> changedClues(MysteryNpc npc, Set<Long> held) {
        Map<Long, Long> last = lastLines(npc, EventKind.EVIDENCE, SessionEvent::getClueId);
        return last.keySet().stream().filter(held::contains)
                .filter(c -> !lineId(line(npc, d -> c.equals(d.getClueId()), held)).equals(last.get(c)))
                .toList();
    }

    /** 이 인물에게 한 행동(질문 · 보여 주기)마다 마지막에 들은 말 id (기본 말 = 0) */
    private Map<Long, Long> lastLines(MysteryNpc npc, EventKind kind, Function<SessionEvent, Long> target) {
        Map<Long, Long> last = new java.util.LinkedHashMap<>();
        events.stream().filter(e -> e.getKind() == kind && npc.getId().equals(e.getNpcId()) && target.apply(e) != null)
                .forEach(e -> last.put(target.apply(e), e.getDialogueId() == null ? 0L : e.getDialogueId()));
        return last;
    }

    private static Long lineId(Optional<MysteryDialogue> said) {
        return said.map(MysteryDialogue::getId).orElse(0L);
    }

    /**
     * 인물이 그 대상에 하는 말: 지금 단계 이하에서 열렸고 여는 조건(V28)을 채운 말 중 가장 늦게 열린 것.
     * 같으면 조건이 있는 말이 먼저 (처음 말 → 단서를 더 모은 뒤의 말), 그다음 나중에 넣은 말
     */
    private Optional<MysteryDialogue> line(MysteryNpc npc, Predicate<MysteryDialogue> target, Set<Long> held) {
        return content.dialogues().stream()
                .filter(d -> npc.getId().equals(d.getNpcId()) && target.test(d) && d.getOpensAtStage() <= stage()
                        && d.isOpenWith(held))
                .max(Comparator.comparingInt(MysteryDialogue::getOpensAtStage)
                        .thenComparingInt(d -> d.getRequirements().isEmpty() ? 0 : 1)
                        .thenComparing(d -> d.getId() == null ? 0L : d.getId()));
    }

    private Optional<SessionEvent> event(Long id) {
        return id == null ? Optional.empty() : events.stream().filter(e -> id.equals(e.getId())).findFirst();
    }

    private SessionEvent noteEvent(Long noteId) {
        return event(noteId).filter(e -> e.getKind() == EventKind.NOTE)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    /**
     * 수첩에 보이는 단서: 처음부터 있던 것 + 현장 보고로 찾은 것 + (V28) 말 · 맞대 보기로 얻은 것 + 모두에게 보낸 질문의 답이
     * 준 것 + 히든 문제를 연 뒤의 자료. 적어서 생긴 단서(6-5)는 빼고
     */
    Set<Long> visibleClueIds() {
        Set<Long> ids = new LinkedHashSet<>();
        content.clues().stream().filter(MysteryClue::isInitial).forEach(c -> ids.add(c.getId()));
        events.stream().filter(e -> e.getKind() != EventKind.NOTE && e.getGainedClueId() != null)
                .forEach(e -> ids.add(e.getGainedClueId()));
        if (hiddenOpened()) {
            content.clues().stream().filter(MysteryClue::isHidden).forEach(c -> ids.add(c.getId()));
        }
        // 모두에게 보낸 질문: 여는 단서를 가지면 보내진 것으로 보고, 답이 주는 단서를 더한다 (그 단서가 다른 질문을 열 수 있어 반복)
        boolean grew = true;
        while (grew) {
            grew = false;
            for (MysteryDialogue d : broadcastReplies(ids)) {
                if (d.getGivesClueId() != null && ids.add(d.getGivesClueId())) {
                    grew = true;
                }
            }
        }
        return ids;
    }

    /** 보내진 모두에게 보낸 질문의 답들 (인물마다 열린 말 하나) */
    private List<MysteryDialogue> broadcastReplies(Set<Long> held) {
        List<MysteryDialogue> replies = new ArrayList<>();
        for (MysteryQuestion q : content.questions()) {
            if (!q.isBroadcast() || !held.contains(q.getBroadcastClueId())) {
                continue;
            }
            for (MysteryNpc npc : content.npcs()) {
                line(npc, d -> q.getId().equals(d.getQuestionId()), held).ifPresent(replies::add);
            }
        }
        return replies;
    }

    /** 지금 단계에 단서가 하나라도 열린 곳 (단서 순서대로) */
    List<String> openLocations() {
        return content.clues().stream()
                .filter(c -> c.getLocation() != null && c.getOpensAtStage() <= stage())
                .map(MysteryClue::getLocation).distinct().toList();
    }

    private Set<Long> notedTalkIds() {
        return events.stream().filter(e -> e.getKind() == EventKind.NOTE)
                .map(SessionEvent::getRefEventId).collect(Collectors.toSet());
    }

    // ---------------------------------------------------------------- 화면

    public MysterySessionResponse view() {
        MysteryCase c = content.mysteryCase();
        Set<Long> visible = visibleClueIds();
        List<MysteryClueResponse> clues = content.clues().stream().filter(cl -> visible.contains(cl.getId()))
                .map(cl -> new MysteryClueResponse(cl.getId(), cl.getName(), cl.getBody(), cl.getLocation()))
                .toList();
        List<MysteryNoteResponse> notes = events.stream().filter(e -> e.getKind() == EventKind.NOTE)
                .map(n -> event(n.getRefEventId()).map(talk -> new MysteryNoteResponse(n.getId(), speaker(talk), talkLine(talk))))
                .flatMap(Optional::stream).toList();
        Set<Long> noted = notedTalkIds();
        List<MysteryLogEntry> log = events.stream().filter(e -> e.getKind() != EventKind.NOTE)
                .map(e -> entry(e, noted)).toList();
        boolean chat = content.isChatMode();
        // 1대1 대화 방식: 인물마다 지금 열린 말이 있는 질문만 (질문 목록도 그 합)
        Map<Long, List<Long>> askable = new java.util.LinkedHashMap<>();
        if (chat) {
            for (MysteryNpc n : content.npcs()) {
                askable.put(n.getId(), content.questions().stream()
                        .filter(q -> !q.isBroadcast() && q.getOpensAtStage() <= stage()
                                && line(n, d -> q.getId().equals(d.getQuestionId()), visible).isPresent())
                        .map(MysteryQuestion::getId).toList());
            }
        }
        Set<Long> askableIds = askable.values().stream().flatMap(List::stream).collect(Collectors.toSet());
        List<MysteryQuestionResponse> questions = content.questions().stream()
                .filter(q -> q.getOpensAtStage() <= stage() && !q.isBroadcast() && (!chat || askableIds.contains(q.getId())))
                .map(q -> new MysteryQuestionResponse(q.getId(), q.getText(), List.copyOf(q.getKeywords())))
                .toList();
        List<MysteryNpcResponse> npcs = content.npcs().stream()
                .map(n -> chat
                        ? new MysteryNpcResponse(n.getId(), n.getName(), n.getRole(), askable.getOrDefault(n.getId(), List.of()),
                                changedQuestions(n, askable.getOrDefault(n.getId(), List.of()), visible), changedClues(n, visible))
                        : new MysteryNpcResponse(n.getId(), n.getName(), n.getRole(), List.of()))
                .toList();
        return new MysterySessionResponse(session.getId(), c.getId(), c.getTitle(), c.introLines(), c.getReporterName(),
                session.getStatus(), stage(), session.getElapsedMs(), stages(), npcs, questions, openLocations(),
                places(visible), clues, notes, log, ending(), session.isRetried(), content.themeSlug(),
                session.getStartStage(), chat, broadcasts(visible), memoView(), accusationView(visible), hiddenView(),
                visibleImages(visible).stream().map(i -> new com.single.snsanimal.mystery.dto.MysteryImageResponse(i.id(), i.key(), i.reveal(),
                        i.reveal() == ImageReveal.CLUE ? clueIdOf(i.clueKey()) : null, i.alt(), i.overlays(), speakerOf(i))).toList(),
                content.icons());
    }

    /**
     * 지금 볼 수 있는 사건 그림 (V30): 처음부터 / 그 단서를 가짐 / 진실 엔딩 뒤 / 히든 문제를 연 뒤 / 히든을 푼 뒤.
     * 누르는 자리(HOTSPOT)는 히든 문제가 있는 사건에서 진실 엔딩 뒤 그림에만 의미가 있다
     */
    public List<CaseImage> visibleImages() {
        return visibleImages(visibleClueIds());
    }

    private List<CaseImage> visibleImages(Set<Long> held) {
        boolean truth = session.getEndingKind() == EndingKind.TRUE;
        return content.images().stream().filter(i -> switch (i.reveal()) {
            case ALWAYS, COVER, AVATAR -> true;
            case CLUE -> {
                Long clueId = clueIdOf(i.clueKey());
                yield clueId != null && held.contains(clueId);
            }
            case ENDING -> truth;
            case HIDDEN -> truth && hiddenOpened();
            case SOLVED -> truth && hiddenSolved();
        }).toList();
    }

    /** 인물 그림(V32)의 말하는 사람 이름: 인물 key → 이름, 'muse' → 뮤즈 */
    private String speakerOf(CaseImage image) {
        if (image.reveal() != ImageReveal.AVATAR) {
            return null;
        }
        if (MUSE_AVATAR.equals(image.clueKey())) {
            return "뮤즈";
        }
        return content.npcs().stream().filter(n -> image.clueKey().equals(n.getContentKey()))
                .map(MysteryNpc::getName).findFirst().orElse(null);
    }

    /** 뮤즈의 인물 그림 key (V32) */
    public static final String MUSE_AVATAR = "muse";

    private Long clueIdOf(String clueKey) {
        return clueKey == null ? null : content.clues().stream().filter(c -> clueKey.equals(c.getContentKey()))
                .map(MysteryClue::getId).findFirst().orElse(null);
    }

    private List<com.single.snsanimal.mystery.dto.MysteryBroadcastResponse> broadcasts(Set<Long> held) {
        List<com.single.snsanimal.mystery.dto.MysteryBroadcastResponse> list = new ArrayList<>();
        for (MysteryQuestion q : content.questions()) {
            if (!q.isBroadcast() || !held.contains(q.getBroadcastClueId())) {
                continue;
            }
            List<com.single.snsanimal.mystery.dto.MysteryBroadcastReply> replies = new ArrayList<>();
            for (MysteryNpc npc : content.npcs()) {
                line(npc, d -> q.getId().equals(d.getQuestionId()), held).ifPresent(d ->
                        replies.add(new com.single.snsanimal.mystery.dto.MysteryBroadcastReply(npc.getName(), d.getLine())));
            }
            list.add(new com.single.snsanimal.mystery.dto.MysteryBroadcastResponse(q.getText(), replies));
        }
        return list;
    }

    private com.single.snsanimal.mystery.dto.MysteryMemoResponse memoView() {
        if (content.mysteryCase().getMemoClueId() == null) {
            return null;
        }
        Optional<SessionEvent> memo = memoEvent();
        return new com.single.snsanimal.mystery.dto.MysteryMemoResponse(session.isPlaying() && memoOpen(), memo.isPresent(),
                memo.map(SessionEvent::getNpcId).orElse(null));
    }

    /** 칸 나눈 지목의 칸이 아직 안 열렸는지 (V33): 그 칸을 여는 단서가 있는데 못 얻음. 첫 칸의 여는 단서는 지목 전체를 연다 */
    private static boolean slotLocked(MysteryStage slot, Set<Long> held) {
        return slot.getOpenClueId() != null && !held.contains(slot.getOpenClueId());
    }

    private com.single.snsanimal.mystery.dto.MysteryAccusationResponse accusationView(Set<Long> held) {
        Optional<MysteryStage> head = content.accusation();
        if (head.isEmpty()) {
            return null;
        }
        MysteryStage h = head.get();
        boolean open = session.isPlaying() && (h.getOpenClueId() == null || held.contains(h.getOpenClueId()));
        List<MysteryStageResponse> slots = open ? content.slots(h.getStageNo()).stream()
                .map(s -> slotLocked(s, held) // 안 열린 칸 (V33): 질문만 — 보기를 미리 보이면 답의 실마리가 된다
                        ? new MysteryStageResponse(s.getStageNo(), s.getTitle(), false, s.getQuestion(), s.isMultiple(),
                                0, List.of(), List.of(), true)
                        : new MysteryStageResponse(s.getStageNo(), s.getTitle(), false, s.getQuestion(), s.isMultiple(),
                                s.getEvidenceCount(),
                                content.options(s).stream().map(o -> new MysteryOptionResponse(o.getId(), o.getLabel())).toList(),
                                List.of()))
                .toList() : List.of();
        int daily = h.getDailyAttempts();
        int remaining = today == null ? daily : (int) Math.max(0, daily - usedOn(today));
        Integer lastScore = events.stream().filter(e -> e.getKind() == EventKind.DEDUCTION && e.getScore() != null)
                .reduce((a, b) -> b).map(SessionEvent::getScore).orElse(null);
        return new com.single.snsanimal.mystery.dto.MysteryAccusationResponse(open, open ? h.getTitle() : null, slots,
                daily, remaining, lastScore);
    }

    private com.single.snsanimal.mystery.dto.MysteryHiddenResponse hiddenView() {
        if (!hiddenAvailable()) {
            return null;
        }
        boolean opened = hiddenOpened();
        boolean solved = hiddenSolved();
        Optional<MysteryEnding> ending = solved
                ? content.endings().stream().filter(e -> e.getKind() == EndingKind.HIDDEN).findFirst() : Optional.empty();
        return new com.single.snsanimal.mystery.dto.MysteryHiddenResponse(opened,
                opened ? content.mysteryCase().getHiddenQuestion() : null, solved,
                ending.map(MysteryEnding::getTitle).orElse(null), ending.map(MysteryEnding::getBody).orElse(null));
    }

    /**
     * 살펴볼 곳마다 상태. 안 살펴봄 → 살펴봤고 지금 단계에 남은 단서가 있음 → 다 봄 (다음 단계에 새 단서가 열리면 다시 '더 있음').
     * fresh: 그곳의 첫 단서가 지금 단계(2단계부터)에 열렸고 아직 안 살펴봤다
     */
    List<MysteryPlaceResponse> places(Set<Long> visible) {
        Set<String> reported = events.stream().filter(e -> e.getKind() == EventKind.REPORT)
                .map(SessionEvent::getLocation).collect(Collectors.toSet());
        int first = content.stages().isEmpty() ? 1 : content.stages().get(0).getStageNo();
        return openLocations().stream().map(place -> {
            List<MysteryClue> here = content.clues().stream()
                    .filter(c -> place.equals(c.getLocation()) && c.getOpensAtStage() <= stage()).toList();
            boolean left = here.stream().anyMatch(c -> !visible.contains(c.getId()));
            PlaceState state = !reported.contains(place) ? PlaceState.UNVISITED : left ? PlaceState.MORE : PlaceState.DONE;
            int opensAt = here.stream().mapToInt(MysteryClue::getOpensAtStage).min().orElse(first);
            boolean fresh = state == PlaceState.UNVISITED && stage() > first && opensAt == stage();
            return new MysteryPlaceResponse(place, state, fresh);
        }).toList();
    }

    /** 방금 한 행동의 기록 한 줄 (NOTE 는 기록에 안 보이니 null) */
    public MysteryLogEntry entry(SessionEvent event) {
        return event.getKind() == EventKind.NOTE ? null : entry(event, notedTalkIds());
    }

    private List<MysteryStageResponse> stages() {
        List<MysteryStageResponse> list = new ArrayList<>();
        for (MysteryStage s : content.stages()) {
            if (s.isAccusation()) {
                continue; // 칸 나눈 지목은 accusation 으로 따로
            }
            boolean solved = s.getStageNo() < stage();
            boolean open = s.getStageNo() <= stage();
            List<MysteryOption> options = content.options(s);
            list.add(new MysteryStageResponse(s.getStageNo(), s.getTitle(), solved,
                    open ? s.getQuestion() : null, s.isMultiple(), open ? s.getEvidenceCount() : 0,
                    open ? options.stream().map(o -> new MysteryOptionResponse(o.getId(), o.getLabel())).toList() : List.of(),
                    solved ? options.stream().filter(MysteryOption::isCorrect).map(MysteryOption::getLabel).toList() : List.of()));
        }
        return list;
    }

    private MysteryEndingResponse ending() {
        if (session.getEndingKind() == null) {
            return null;
        }
        Optional<MysteryEnding> row = content.endings().stream()
                .filter(e -> e.getId() != null && e.getId().equals(session.getEndingId())).findFirst();
        List<MysteryEvidenceVerdict> evidence = session.getEndingKind() == EndingKind.WRONGFUL
                || content.accusation().isPresent() ? List.of() : finalEvidence();
        return new MysteryEndingResponse(session.getEndingKind(),
                row.map(MysteryEnding::getTitle).orElse(null), row.map(MysteryEnding::getBody).orElse(null), evidence,
                session.isRetried(), session.canRetry());
    }

    /** 재도전한 판의 첫 지목 기록 (그 줄은 '다시 지목하기로 했다' 로 보인다). 없으면 null */
    private Long firstAccusationId() {
        if (!session.isRetried()) {
            return null;
        }
        return events.stream()
                .filter(e -> e.getKind() == EventKind.DEDUCTION && e.getStageNo() == content.lastStageNo())
                .findFirst().map(SessionEvent::getId).orElse(null);
    }

    /** 마지막 지목에 낸 증거마다 인정됐는지 (기록된 answer 'o:..|c:..|n:..' 를 다시 읽는다). 판이 끝난 뒤에만 쓴다 */
    private List<MysteryEvidenceVerdict> finalEvidence() {
        Optional<MysteryStage> last = content.stage(content.lastStageNo());
        Optional<SessionEvent> accusation = events.stream()
                .filter(e -> e.getKind() == EventKind.DEDUCTION && e.getStageNo() == content.lastStageNo())
                .reduce((a, b) -> b);
        if (last.isEmpty() || accusation.isEmpty() || accusation.get().getAnswer() == null) {
            return List.of();
        }
        List<Long> accepted = content.acceptedEvidence(last.get());
        Set<Long> counted = new HashSet<>(); // 같은 근거를 두 번 내면 두 번째는 인정하지 않는다 (판정과 같게)
        List<MysteryEvidenceVerdict> list = new ArrayList<>();
        for (String part : accusation.get().getAnswer().split("\\|")) {
            if (part.length() <= 2 || part.charAt(1) != ':') {
                continue;
            }
            for (String raw : part.substring(2).split(",")) {
                if (part.charAt(0) == 'p') { // 모순 묶음 'a+b'
                    String[] ab = raw.split("\\+");
                    if (ab.length != 2) {
                        continue;
                    }
                    List<Long> pair = List.of(Long.valueOf(ab[0]), Long.valueOf(ab[1]));
                    List<String> lines = pair.stream().map(this::event).flatMap(Optional::stream)
                            .map(n -> event(n.getRefEventId())).flatMap(Optional::stream)
                            .map(talk -> "“" + talkLine(talk) + "”").toList();
                    String who = event(pair.get(0)).flatMap(n -> event(n.getRefEventId())).map(this::speaker).orElse("");
                    Long clue = pairClue(pair, accepted);
                    list.add(new MysteryEvidenceVerdict("모순 · " + who + " " + String.join(" ↔ ", lines),
                            clue != null && accepted.contains(clue) && counted.add(clue)));
                    continue;
                }
                Long id = Long.valueOf(raw);
                if (part.charAt(0) == 'c') {
                    content.clue(id).ifPresent(cl -> list.add(new MysteryEvidenceVerdict("단서 · " + cl.getName(),
                            accepted.contains(cl.getId()) && counted.add(cl.getId()))));
                } else if (part.charAt(0) == 'n') {
                    event(id).ifPresent(note -> event(note.getRefEventId()).ifPresent(talk -> {
                        Long gained = note.getGainedClueId();
                        list.add(new MysteryEvidenceVerdict("적은 말 · " + speaker(talk) + " “" + talkLine(talk) + "”",
                                gained != null && accepted.contains(gained) && counted.add(gained)));
                    }));
                }
            }
        }
        return list;
    }

    private MysteryLogEntry entry(SessionEvent e, Set<Long> noted) {
        return switch (e.getKind()) {
            case REPORT -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), e.getLocation(),
                    content.mysteryCase().getReporterName(),
                    content.clue(e.getGainedClueId())
                            .map(cl -> cl.getReportLine() != null ? cl.getReportLine() : cl.getName())
                            .orElse(content.mysteryCase().getNothingLine()),
                    null, false);
            case QUESTION -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(),
                    content.question(e.getQuestionId()).map(MysteryQuestion::getText).orElse(null),
                    speaker(e), talkLine(e), null, noted.contains(e.getId()), e.getDialogueId() == null,
                    clueName(e.getGainedClueId()), null, null);
            case EVIDENCE -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), shownLabel(e),
                    speaker(e), talkLine(e), null, noted.contains(e.getId()), e.getDialogueId() == null,
                    clueName(e.getGainedClueId()), null, null);
            case COMPARE -> {
                List<Long> pair = parseIds(e.getAnswer());
                String label = pair.stream().map(this::clueName).filter(Objects::nonNull).collect(Collectors.joining(" ↔ "));
                Optional<MysteryCombination> combo = pair.size() == 2 ? combination(pair.get(0), pair.get(1)) : Optional.empty();
                yield new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), label, null,
                        combo.map(MysteryCombination::getLine).orElse(content.mysteryCase().getNothingLine()),
                        combo.isPresent(), false, combo.isEmpty(), clueName(e.getGainedClueId()), null, null);
            }
            case MEMO -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), null,
                    null, content.npc(e.getNpcId()).map(MysteryNpc::getName).orElse(null), null, false);
            case HIDDEN -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), null, null,
                    content.mysteryCase().getHiddenQuestion(), null, false);
            case SOLVE -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), e.getAnswer(), null, null,
                    e.getCorrect(), false);
            case DEDUCTION -> {
                if (e.getScore() != null) { // 칸 나눈 지목: 맞은 칸 수만
                    int total = content.slots(e.getStageNo()).size();
                    yield new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(),
                            content.stage(e.getStageNo()).map(MysteryStage::getTitle).orElse(null), null, null,
                            e.getCorrect(), false, false, null, e.getScore(), total);
                }
                Optional<MysteryStage> s = content.stage(e.getStageNo());
                boolean last = e.getStageNo() >= content.lastStageNo();
                boolean correct = Boolean.TRUE.equals(e.getCorrect());
                if (last && e.getId() != null && e.getId().equals(firstAccusationId())) {
                    yield new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(),
                            s.map(MysteryStage::getTitle).orElse(null), null, RETRY_LINE, null, false);
                }
                yield new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(),
                        s.map(MysteryStage::getTitle).orElse(null), content.mysteryCase().getReporterName(),
                        !last && correct ? s.map(MysteryStage::getSolvedLine).orElse(null) : null,
                        last ? null : correct, false);
            }
            case NOTE -> null;
        };
    }

    private String clueName(Long clueId) {
        return content.clue(clueId).map(MysteryClue::getName).orElse(null);
    }

    private static List<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(csv.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .map(Long::valueOf).toList();
    }

    private String speaker(SessionEvent talk) {
        return content.npc(talk.getNpcId()).map(MysteryNpc::getName).orElse(null);
    }

    private String talkLine(SessionEvent talk) {
        return content.dialogue(talk.getDialogueId()).map(MysteryDialogue::getLine)
                .orElseGet(() -> content.npc(talk.getNpcId()).map(n -> n.defaultLineFor(defaultSeed(talk))).orElse(null));
    }

    /** 기본 말을 고르는 값 (V34): 보여 준 단서 → 물은 질문 → 보여 준 적은 말 → 행동 id */
    private static long defaultSeed(SessionEvent talk) {
        Long seed = talk.getClueId() != null ? talk.getClueId() : talk.getQuestionId() != null ? talk.getQuestionId()
                : talk.getRefEventId() != null ? talk.getRefEventId() : talk.getId();
        return seed == null ? 0L : seed;
    }

    /** 보여 준 것: 단서 이름, 또는 수첩에 적은 말 */
    private String shownLabel(SessionEvent e) {
        if (e.getClueId() != null) {
            return content.clue(e.getClueId()).map(MysteryClue::getName).orElse(null);
        }
        return event(e.getRefEventId()).flatMap(n -> event(n.getRefEventId())).map(this::talkLine).orElse(null);
    }
}
