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

    public MysteryPlay(CaseContent content, PlaySession session, List<SessionEvent> events) {
        this.content = content;
        this.session = session;
        this.events = new ArrayList<>(events);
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

    public SessionEvent ask(Long npcId, Long questionId) {
        session.assertPlaying();
        MysteryNpc npc = npc(npcId);
        MysteryQuestion question = content.question(questionId)
                .filter(q -> q.getOpensAtStage() <= stage())
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
        Long dialogueId = line(npc, d -> question.getId().equals(d.getQuestionId())).map(MysteryDialogue::getId).orElse(null);
        return SessionEvent.question(session.getId(), stage(), npc.getId(), question.getId(), dialogueId);
    }

    /** clueId(수첩의 단서)와 noteId(수첩에 적은 말) 중 하나만 */
    public SessionEvent show(Long npcId, Long clueId, Long noteId) {
        session.assertPlaying();
        MysteryNpc npc = npc(npcId);
        if ((clueId == null) == (noteId == null)) {
            throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        }
        Long shown;
        if (clueId != null) {
            if (!visibleClueIds().contains(clueId)) {
                throw new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
            }
            shown = clueId;
        } else {
            shown = noteEvent(noteId).getGainedClueId(); // 숨은 단서가 없는 메모면 null → 기본 말
        }
        Long dialogueId = shown == null ? null
                : line(npc, d -> shown.equals(d.getClueId())).map(MysteryDialogue::getId).orElse(null);
        return SessionEvent.evidence(session.getId(), stage(), npc.getId(), clueId, noteId, dialogueId);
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

    private Optional<MysteryDialogue> line(MysteryNpc npc, Predicate<MysteryDialogue> target) {
        return content.dialogues().stream()
                .filter(d -> npc.getId().equals(d.getNpcId()) && target.test(d) && d.getOpensAtStage() <= stage())
                .max(Comparator.comparingInt(MysteryDialogue::getOpensAtStage));
    }

    private Optional<SessionEvent> event(Long id) {
        return id == null ? Optional.empty() : events.stream().filter(e -> id.equals(e.getId())).findFirst();
    }

    private SessionEvent noteEvent(Long noteId) {
        return event(noteId).filter(e -> e.getKind() == EventKind.NOTE)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    /** 수첩에 보이는 단서: 처음부터 있던 것 + 현장 보고로 찾은 것 (적어서 생긴 단서는 빼고) */
    Set<Long> visibleClueIds() {
        Set<Long> ids = new LinkedHashSet<>();
        content.clues().stream().filter(MysteryClue::isInitial).forEach(c -> ids.add(c.getId()));
        events.stream().filter(e -> e.getKind() == EventKind.REPORT && e.getGainedClueId() != null)
                .forEach(e -> ids.add(e.getGainedClueId()));
        return ids;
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
        List<MysteryQuestionResponse> questions = content.questions().stream()
                .filter(q -> q.getOpensAtStage() <= stage())
                .map(q -> new MysteryQuestionResponse(q.getId(), q.getText(), List.copyOf(q.getKeywords())))
                .toList();
        List<MysteryNpcResponse> npcs = content.npcs().stream()
                .map(n -> new MysteryNpcResponse(n.getId(), n.getName(), n.getRole())).toList();
        return new MysterySessionResponse(session.getId(), c.getId(), c.getTitle(), c.introLines(), c.getReporterName(),
                session.getStatus(), stage(), session.getElapsedMs(), stages(), npcs, questions, openLocations(),
                places(visible), clues, notes, log, ending(), session.isRetried(), content.themeSlug(),
                session.getStartStage());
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
        List<MysteryEvidenceVerdict> evidence = session.getEndingKind() == EndingKind.WRONGFUL ? List.of() : finalEvidence();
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
                    speaker(e), talkLine(e), null, noted.contains(e.getId()), e.getDialogueId() == null);
            case EVIDENCE -> new MysteryLogEntry(e.getId(), e.getKind(), e.getStageNo(), shownLabel(e),
                    speaker(e), talkLine(e), null, noted.contains(e.getId()), e.getDialogueId() == null);
            case DEDUCTION -> {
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

    private String speaker(SessionEvent talk) {
        return content.npc(talk.getNpcId()).map(MysteryNpc::getName).orElse(null);
    }

    private String talkLine(SessionEvent talk) {
        return content.dialogue(talk.getDialogueId()).map(MysteryDialogue::getLine)
                .orElseGet(() -> content.npc(talk.getNpcId()).map(MysteryNpc::getDefaultLine).orElse(null));
    }

    /** 보여 준 것: 단서 이름, 또는 수첩에 적은 말 */
    private String shownLabel(SessionEvent e) {
        if (e.getClueId() != null) {
            return content.clue(e.getClueId()).map(MysteryClue::getName).orElse(null);
        }
        return event(e.getRefEventId()).flatMap(n -> event(n.getRefEventId())).map(this::talkLine).orElse(null);
    }
}
