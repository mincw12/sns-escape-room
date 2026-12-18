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
public class AdminMysteryService {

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

    // ---------------------------------------------------------------- 넣기

    @Transactional
    public AdminMysteryContentResponse replace(Long themeId, AdminMysteryContentRequest request) {
        EscapeTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
        if (theme.getKind() != ThemeKind.MYSTERY) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "머더 미스터리 테마가 아닙니다.");
        }
        validate(request);

        MysteryCase mysteryCase = caseRepository.findByThemeIdIn(List.of(themeId)).stream().findFirst().orElse(null);
        int deletedPlays = 0;
        if (mysteryCase == null) {
            mysteryCase = caseRepository.save(MysteryCase.of(themeId, request.getTitle().strip(), request.getIntro().strip(),
                    request.getReporterName().strip(), request.getNothingLine().strip(), false));
            chatRoomService.ensureThemeReviewRoom(themeId); // 사건 후기 방 (V24)
        } else {
            if (mysteryCase.isReleased()) {
                throw new BusinessException(ErrorCode.MYSTERY_RELEASED);
            }
            deletedPlays = clear(mysteryCase.getId());
            mysteryCase.updateInfo(request.getTitle().strip(), request.getIntro().strip(),
                    request.getReporterName().strip(), request.getNothingLine().strip());
        }
        insert(mysteryCase.getId(), request);
        return new AdminMysteryContentResponse(readiness(List.of(themeId)).get(themeId), deletedPlays);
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

    /** 옛 내용과 플레이 기록을 지운다 (외래 키 순서대로). 지운 판 수를 돌려준다 */
    private int clear(Long caseId) {
        jdbc.update("DELETE e FROM session_event e JOIN play_session s ON s.id = e.session_id WHERE s.case_id = ?", caseId);
        int plays = jdbc.update("DELETE FROM play_session WHERE case_id = ?", caseId);
        jdbc.update("DELETE FROM mystery_ending WHERE case_id = ?", caseId);
        jdbc.update("DELETE d FROM mystery_dialogue d JOIN mystery_npc n ON n.id = d.npc_id WHERE n.case_id = ?", caseId);
        jdbc.update("DELETE e FROM mystery_stage_evidence e JOIN mystery_stage s ON s.id = e.stage_id WHERE s.case_id = ?", caseId);
        jdbc.update("DELETE o FROM mystery_option o JOIN mystery_stage s ON s.id = o.stage_id WHERE s.case_id = ?", caseId);
        jdbc.update("DELETE k FROM mystery_question_keyword k JOIN mystery_question q ON q.id = k.question_id WHERE q.case_id = ?", caseId);
        jdbc.update("DELETE FROM mystery_question WHERE case_id = ?", caseId);
        jdbc.update("DELETE FROM mystery_stage WHERE case_id = ?", caseId);
        jdbc.update("DELETE FROM mystery_clue WHERE case_id = ?", caseId);
        jdbc.update("DELETE FROM mystery_npc WHERE case_id = ?", caseId);
        return plays;
    }

    /** 검사를 마친 내용을 넣는다. key → 새 id 를 이어 가며 서로 가리키는 것을 잇는다 */
    private void insert(Long caseId, AdminMysteryContentRequest r) {
        Map<String, Long> npcIds = new HashMap<>();
        int seq = 0;
        for (var n : r.getNpcs()) {
            MysteryNpc saved = npcRepository.save(MysteryNpc.of(caseId, ++seq, n.getName().strip(), blankToNull(n.getRole()),
                    n.getDefaultLine().strip()));
            npcIds.put(n.getKey(), saved.getId());
        }

        Map<String, Long> clueIds = new HashMap<>();
        seq = 0;
        for (ClueInput c : list(r.getClues())) {
            String name = c.getName().strip();
            String body = c.getBody().strip();
            MysteryClue clue = switch (c.getKind()) {
                case INITIAL -> MysteryClue.initial(caseId, ++seq, name, body);
                case FOUND -> MysteryClue.found(caseId, ++seq, name, body, c.getLocation().strip(),
                        blankToNull(c.getReportLine()), stageOr1(c.getOpensAtStage()));
                case STATEMENT -> MysteryClue.statement(caseId, ++seq, name, body);
            };
            clueIds.put(c.getKey(), clueRepository.save(clue).getId());
        }

        Map<String, Long> questionIds = new HashMap<>();
        seq = 0;
        for (QuestionInput q : list(r.getQuestions())) {
            List<String> keywords = q.getKeywords().stream().map(String::strip).distinct().toList();
            MysteryQuestion saved = questionRepository.save(MysteryQuestion.of(caseId, ++seq, q.getText().strip(),
                    stageOr1(q.getOpensAtStage()), keywords));
            questionIds.put(q.getKey(), saved.getId());
        }

        Map<String, Long> optionIds = new HashMap<>();
        int stageNo = 0;
        for (StageInput s : r.getStages()) {
            int evidenceCount = s.getEvidenceCount() == null ? 0 : s.getEvidenceCount();
            MysteryStage stage = stageRepository.save(MysteryStage.of(caseId, ++stageNo, s.getTitle().strip(),
                    s.getQuestion().strip(), Boolean.TRUE.equals(s.getMultiple()), evidenceCount, blankToNull(s.getSolvedLine())));
            int optionSeq = 0;
            for (OptionInput o : s.getOptions()) {
                MysteryOption saved = optionRepository.save(MysteryOption.of(stage.getId(), ++optionSeq, o.getLabel().strip(),
                        Boolean.TRUE.equals(o.getCorrect())));
                optionIds.put(o.getKey(), saved.getId());
            }
            for (String clueKey : new LinkedHashSet<>(list(s.getEvidence()))) {
                stageEvidenceRepository.save(MysteryStageEvidence.of(stage.getId(), clueIds.get(clueKey)));
            }
        }

        for (DialogueInput d : list(r.getDialogues())) {
            Long npcId = npcIds.get(d.getNpc());
            int opens = stageOr1(d.getOpensAtStage());
            String line = d.getLine().strip();
            dialogueRepository.save(d.getQuestion() != null
                    ? MysteryDialogue.toQuestion(npcId, questionIds.get(d.getQuestion()), opens, line,
                    d.getNoteClue() == null ? null : clueIds.get(d.getNoteClue()))
                    : MysteryDialogue.toClue(npcId, clueIds.get(d.getClue()), opens, line));
        }

        for (EndingInput e : list(r.getEndings())) {
            endingRepository.save(MysteryEnding.of(caseId, e.getKind(), e.getOption() == null ? null : optionIds.get(e.getOption()),
                    e.getTitle().strip(), e.getBody().strip()));
        }
        stageRepository.flush(); // 같은 트랜잭션에서 이어 읽는 준비 정도(JDBC) 전에 열쇠 낱말까지 DB 로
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
