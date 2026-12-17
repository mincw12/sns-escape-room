package com.single.snsanimal.mystery;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.dto.MysteryEvidenceVerdict;
import com.single.snsanimal.mystery.dto.MysteryLogEntry;
import com.single.snsanimal.mystery.dto.MysteryPlaceResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import com.single.snsanimal.mystery.dto.MysteryStageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 머더 미스터리 규칙. 실제 사건 대신 만든 예시 사건을 쓴다 (정답 · 대사를 저장소에 남기지 않으려고).
 * 1단계 '언제' (아침) → 2단계 '누구' (정원사 · 요리사, 여럿) → 3단계 '범인' (정원사 + 증거 2개: 장갑 · 증언)
 */
class MysteryPlayTest {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 17, 21, 0);

    CaseContent content;
    PlaySession session;
    MysteryPlay play;
    long nextEventId = 1000;

    @BeforeEach
    void setUp() {
        MysteryCase c = id(MysteryCase.of(9L, "사라진 열쇠", "비 오는 밤.\n열쇠가 사라졌다.", "조수", "더 볼 게 없어요.", true), 1L);
        MysteryStage s1 = id(MysteryStage.of(1L, 1, "언제", "언제 사라졌나?", false, 0, "시각이 좁혀졌어요."), 10L);
        MysteryStage s2 = id(MysteryStage.of(1L, 2, "누구", "누가 들어갈 수 있었나?", true, 0, null), 20L);
        MysteryStage s3 = id(MysteryStage.of(1L, 3, "범인", "범인은?", false, 2, null), 30L);
        List<MysteryOption> options = List.of(
                id(MysteryOption.of(10L, 1, "아침", true), 101L), id(MysteryOption.of(10L, 2, "저녁", false), 102L),
                id(MysteryOption.of(20L, 1, "정원사", true), 201L), id(MysteryOption.of(20L, 2, "요리사", true), 202L),
                id(MysteryOption.of(20L, 3, "집사", false), 203L),
                id(MysteryOption.of(30L, 1, "정원사", true), 301L), id(MysteryOption.of(30L, 2, "요리사", false), 302L));
        List<MysteryNpc> npcs = List.of(
                id(MysteryNpc.of(1L, 1, "정원사", "정원을 돌본다", "모르겠소."), 40L),
                id(MysteryNpc.of(1L, 2, "요리사", null, "글쎄요."), 41L));
        List<MysteryClue> clues = List.of(
                id(MysteryClue.initial(1L, 1, "일정표", "아침 일정"), 1L),
                id(MysteryClue.found(1L, 2, "발자국", "젖은 발자국", "정원", "발자국이 있어요.", 1), 2L),
                id(MysteryClue.found(1L, 3, "장갑", "흙 묻은 장갑", "정원", "장갑이 있어요.", 2), 3L),
                id(MysteryClue.found(1L, 4, "쪽지", "찢어진 쪽지", "부엌", null, 1), 4L),
                id(MysteryClue.statement(1L, 5, "증언", "본 적 없다던 열쇠 모양을 말했다"), 5L));
        List<MysteryQuestion> questions = List.of(
                id(MysteryQuestion.of(1L, 1, "어디 있었나요?", 1, List.of("어디")), 50L),
                id(MysteryQuestion.of(1L, 2, "열쇠는요?", 2, List.of("열쇠")), 51L));
        List<MysteryDialogue> dialogues = List.of(
                id(MysteryDialogue.toQuestion(40L, 50L, 1, "정원에 있었소. 둥근 열쇠는 본 적도 없소.", 5L), 60L),
                id(MysteryDialogue.toQuestion(40L, 50L, 2, "말했잖소, 정원이라고.", null), 61L),
                id(MysteryDialogue.toClue(41L, 3L, 1, "그건 정원사 장갑이에요."), 62L),
                id(MysteryDialogue.toClue(40L, 5L, 1, "그, 그건…"), 63L));
        List<MysteryEnding> endings = List.of(
                id(MysteryEnding.of(1L, EndingKind.TRUE, null, "진실", "정원사가 자백했다."), 70L),
                id(MysteryEnding.of(1L, EndingKind.INSUFFICIENT, null, "증거 부족", "정원사는 떠났다."), 71L),
                id(MysteryEnding.of(1L, EndingKind.WRONGFUL, null, "누명", "엉뚱한 사람이 잡혔다."), 72L),
                id(MysteryEnding.of(1L, EndingKind.WRONGFUL, 302L, "요리사의 누명", "요리사가 잡혀갔다."), 73L));
        List<MysteryStageEvidence> evidence = List.of(MysteryStageEvidence.of(30L, 3L), MysteryStageEvidence.of(30L, 5L));
        content = new CaseContent(c, List.of(s3, s1, s2), options, evidence, npcs, clues, questions, dialogues, endings);
        session = id(PlaySession.start(1L, 7L), 500L);
        play = new MysteryPlay(content, session, List.of());
    }

    private static <T> T id(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    /** 저장한 것처럼 id 를 붙여 판에 더한다 */
    private SessionEvent saved(SessionEvent event) {
        id(event, nextEventId++);
        play.append(event);
        return event;
    }

    private void solveStage1And2() {
        saved(play.deduce(List.of(101L), null, null, NOW));
        saved(play.deduce(List.of(201L, 202L), null, null, NOW));
    }

    private void assertError(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(code);
    }

    @Test
    void 처음에는_1단계와_처음부터_가진_것만_보인다() {
        MysterySessionResponse view = play.view();

        assertThat(view.getIntro()).containsExactly("비 오는 밤.", "열쇠가 사라졌다.");
        assertThat(view.getStages()).extracting(MysteryStageResponse::getStageNo).containsExactly(1, 2, 3);
        assertThat(view.getStages().get(0).getOptions()).hasSize(2);
        assertThat(view.getStages().get(1).getQuestion()).isNull(); // 다음 단계는 제목만
        assertThat(view.getStages().get(1).getOptions()).isEmpty();
        assertThat(view.getClues()).extracting("name").containsExactly("일정표");
        assertThat(view.getLocations()).containsExactly("정원", "부엌");
        assertThat(view.getQuestions()).extracting("text").containsExactly("어디 있었나요?");
        // 못 찾은 단서 · 숨은 단서 · 안 들은 대사 · 정답 여부는 내려보내지 않는다
        assertThat(view.toString()).doesNotContain("장갑", "증언", "둥근 열쇠", "correct=true");
    }

    @Test
    void 화면에_테마_주소용_이름을_준다_표지_이미지용() {
        assertThat(play.view().getThemeSlug()).isNull(); // 모르면 없음 (그러데이션만)

        CaseContent withSlug = new CaseContent(content.mysteryCase(), content.stages(),
                content.stages().stream().flatMap(st -> content.options(st).stream()).toList(),
                List.of(MysteryStageEvidence.of(30L, 3L), MysteryStageEvidence.of(30L, 5L)),
                content.npcs(), content.clues(), content.questions(), content.dialogues(), content.endings(), "sample-case");

        assertThat(new MysteryPlay(withSlug, session, List.of()).view().getThemeSlug()).isEqualTo("sample-case");
    }

    @Test
    void 현장_보고는_그곳에서_지금_열린_단서를_하나씩_찾고_다_찾으면_볼_게_없다고_한다() {
        SessionEvent first = saved(play.report("정원"));
        SessionEvent second = saved(play.report("정원")); // 장갑은 2단계부터

        assertThat(first.getGainedClueId()).isEqualTo(2L);
        assertThat(play.entry(first).getLine()).isEqualTo("발자국이 있어요.");
        assertThat(second.getGainedClueId()).isNull();
        assertThat(play.entry(second).getLine()).isEqualTo("더 볼 게 없어요.");
        assertThat(play.entry(second).getSpeaker()).isEqualTo("조수");
        assertThat(play.view().getClues()).extracting("name").containsExactly("일정표", "발자국");
    }

    @Test
    void 보고할_말이_없는_단서는_이름으로_알린다() {
        SessionEvent found = saved(play.report("부엌"));

        assertThat(play.entry(found).getLine()).isEqualTo("쪽지");
    }

    @Test
    void 살펴볼_수_없는_곳은_막는다() {
        assertError(() -> play.report("지하실"), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
    }

    @Test
    void 질문에는_지금_단계까지_열린_가장_늦은_대답을_하고_준비_안_된_질문에는_기본_말을_한다() {
        MysteryLogEntry stage1 = play.entry(saved(play.ask(40L, 50L)));
        MysteryLogEntry other = play.entry(saved(play.ask(41L, 50L)));
        saved(play.deduce(List.of(101L), null, null, NOW));
        MysteryLogEntry stage2 = play.entry(saved(play.ask(40L, 50L)));

        assertThat(stage1.getLine()).isEqualTo("정원에 있었소. 둥근 열쇠는 본 적도 없소.");
        assertThat(stage1.getPrompt()).isEqualTo("어디 있었나요?");
        assertThat(other.getLine()).isEqualTo("글쎄요.");
        assertThat(stage2.getLine()).isEqualTo("말했잖소, 정원이라고.");
        // 따로 할 말이 없어 기본 말을 한 줄만 plain (화면이 흐리게 보여 준다)
        assertThat(stage1.getPlain()).isFalse();
        assertThat(other.getPlain()).isTrue();
        assertThat(stage2.getPlain()).isFalse();
    }

    @Test
    void 아직_안_열린_질문이나_없는_인물에게는_물을_수_없다() {
        assertError(() -> play.ask(40L, 51L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        assertError(() -> play.ask(99L, 50L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
    }

    @Test
    void 증거는_가진_단서만_보여_줄_수_있고_모르는_증거에는_기본_말을_한다() {
        assertError(() -> play.show(41L, 3L, null), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE); // 아직 못 찾음
        assertError(() -> play.show(41L, null, null), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);

        MysteryLogEntry entry = play.entry(saved(play.show(41L, 1L, null)));

        assertThat(entry.getPrompt()).isEqualTo("일정표");
        assertThat(entry.getLine()).isEqualTo("글쎄요.");
        assertThat(entry.getPlain()).isTrue();
    }

    @Test
    void 말을_수첩에_적으면_숨은_단서가_생기지만_화면에는_메모로만_보인다() {
        SessionEvent talk = saved(play.ask(40L, 50L));
        SessionEvent note = saved(play.note(talk.getId()));

        assertThat(play.entry(note)).isNull();
        assertThat(note.getGainedClueId()).isEqualTo(5L);
        MysterySessionResponse view = play.view();
        assertThat(view.getNotes()).singleElement().satisfies(n -> {
            assertThat(n.getSpeaker()).isEqualTo("정원사");
            assertThat(n.getLine()).isEqualTo("정원에 있었소. 둥근 열쇠는 본 적도 없소.");
        });
        assertThat(view.getClues()).extracting("name").doesNotContain("증언");
        assertThat(view.getLog()).singleElement().extracting(MysteryLogEntry::getNoted).isEqualTo(true);

        // 메모를 보여 주면 숨은 단서에 대한 말을 한다
        MysteryLogEntry shown = play.entry(saved(play.show(40L, null, note.getId())));
        assertThat(shown.getLine()).isEqualTo("그, 그건…");
        assertThat(shown.getPrompt()).isEqualTo("정원에 있었소. 둥근 열쇠는 본 적도 없소.");
    }

    @Test
    void 같은_말은_한_번만_적고_대화가_아닌_기록은_적을_수_없다() {
        SessionEvent talk = saved(play.ask(40L, 50L));
        saved(play.note(talk.getId()));
        SessionEvent report = saved(play.report("부엌"));

        assertError(() -> play.note(talk.getId()), ErrorCode.MYSTERY_ALREADY_NOTED);
        assertError(() -> play.note(report.getId()), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
    }

    @Test
    void 추리를_틀려도_벌점_없이_다시_내고_맞히면_다음_단계와_결론이_열린다() {
        SessionEvent wrong = saved(play.deduce(List.of(102L), null, null, NOW));
        assertThat(wrong.getCorrect()).isFalse();
        assertThat(session.getCurrentStage()).isEqualTo(1);
        assertThat(play.entry(wrong).getLine()).isNull();

        SessionEvent right = saved(play.deduce(List.of(101L), null, null, NOW));

        assertThat(right.getCorrect()).isTrue();
        assertThat(right.getAnswer()).isEqualTo("o:101|c:|n:");
        assertThat(play.entry(right).getLine()).isEqualTo("시각이 좁혀졌어요.");
        assertThat(session.getCurrentStage()).isEqualTo(2);
        MysterySessionResponse view = play.view();
        assertThat(view.getStages().get(0).getSolved()).isTrue();
        assertThat(view.getStages().get(0).getConclusion()).containsExactly("아침");
        assertThat(view.getStages().get(1).getOptions()).hasSize(3);
        assertThat(view.getQuestions()).hasSize(2);
    }

    @Test
    void 여럿_고르는_단계는_정답과_똑같이_골라야_맞다() {
        saved(play.deduce(List.of(101L), null, null, NOW));

        assertThat(saved(play.deduce(List.of(201L), null, null, NOW)).getCorrect()).isFalse();
        assertThat(saved(play.deduce(List.of(201L, 202L, 203L), null, null, NOW)).getCorrect()).isFalse();
        assertThat(saved(play.deduce(List.of(202L, 201L), null, null, NOW)).getCorrect()).isTrue();
    }

    @Test
    void 형식이_틀린_추리는_기록하지_않고_막는다() {
        assertError(() -> play.deduce(List.of(101L, 102L), null, null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION); // 하나만
        assertError(() -> play.deduce(List.of(201L), null, null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION); // 다른 단계
        assertError(() -> play.deduce(List.of(), null, null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertError(() -> play.deduce(List.of(101L, 101L), null, null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertError(() -> play.deduce(List.of(101L), List.of(1L), null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION); // 증거 수

        solveStage1And2();
        assertError(() -> play.deduce(List.of(301L), List.of(1L, 3L), null, NOW), // 장갑을 아직 못 찾음
                ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertError(() -> play.deduce(List.of(301L), List.of(1L), List.of(424242L), NOW), // 없는 메모
                ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertThat(session.isPlaying()).isTrue();
    }

    @Test
    void 범인과_증거를_모두_맞히면_진실_엔딩으로_끝나고_더_행동할_수_없다() {
        SessionEvent talk = saved(play.ask(40L, 50L));
        SessionEvent note = saved(play.note(talk.getId()));
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원")); // 2단계부터 장갑

        SessionEvent last = saved(play.deduce(List.of(301L), List.of(3L), List.of(note.getId()), NOW));

        assertThat(last.getCorrect()).isTrue();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.FINISHED);
        assertThat(session.getEndingKind()).isEqualTo(EndingKind.TRUE);
        assertThat(session.getFinishedAt()).isEqualTo(NOW);
        MysterySessionResponse view = play.view();
        assertThat(view.getEnding().getTitle()).isEqualTo("진실");
        assertThat(play.entry(last).getCorrect()).isNull(); // 범인 지목은 엔딩으로 알린다
        assertError(() -> play.report("부엌"), ErrorCode.MYSTERY_SESSION_FINISHED);
        assertError(() -> play.deduce(List.of(301L), List.of(3L), List.of(note.getId()), NOW),
                ErrorCode.MYSTERY_SESSION_FINISHED);
    }

    @Test
    void 범인은_맞혔지만_증거가_틀리면_증거_부족_엔딩() {
        SessionEvent talk = saved(play.ask(41L, 50L)); // 숨은 단서가 없는 말
        SessionEvent note = saved(play.note(talk.getId()));
        solveStage1And2();
        saved(play.report("정원"));

        saved(play.deduce(List.of(301L), List.of(1L), List.of(note.getId()), NOW));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
        assertThat(play.view().getEnding().getTitle()).isEqualTo("증거 부족");
        // 끝난 뒤에는 낸 증거마다 인정됐는지 알려 준다
        assertThat(play.view().getEnding().getEvidence())
                .extracting(MysteryEvidenceVerdict::getLabel, MysteryEvidenceVerdict::getAccepted)
                .containsExactly(tuple("단서 · 일정표", false), tuple("적은 말 · 요리사 “글쎄요.”", false));
    }

    // ---------------------------------------------------------------- 모순 묶음 (같은 인물의 말 두 개 = 증거 한 칸)

    @Test
    void 같은_인물의_말_두_개를_모순으로_묶으면_한_칸으로_인정된다() {
        SessionEvent denial = saved(play.note(saved(play.ask(40L, 50L)).getId()));   // 숨은 단서(증언)가 붙은 말
        solveStage1And2();
        SessionEvent again = saved(play.note(saved(play.ask(40L, 50L)).getId()));    // 2단계부터의 다른 대답 (단서 없음)
        saved(play.report("정원"));
        saved(play.report("정원")); // 장갑

        saved(play.deduce(List.of(301L), List.of(3L), null, List.of(List.of(again.getId(), denial.getId())), NOW));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.TRUE);
        assertThat(play.view().getEnding().getEvidence()).extracting(MysteryEvidenceVerdict::getLabel, MysteryEvidenceVerdict::getAccepted)
                .containsExactly(tuple("단서 · 장갑", true),
                        tuple("모순 · 정원사 “말했잖소, 정원이라고.” ↔ “정원에 있었소. 둥근 열쇠는 본 적도 없소.”", true));
    }

    @Test
    void 인정되는_말이_없는_묶음은_증거_부족() {
        SessionEvent a = saved(play.note(saved(play.ask(41L, 50L)).getId())); // 요리사 기본 말
        SessionEvent b = saved(play.note(saved(play.show(41L, 1L, null)).getId()));
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원"));

        saved(play.deduce(List.of(301L), List.of(3L), null, List.of(List.of(a.getId(), b.getId())), NOW));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
        assertThat(play.view().getEnding().getEvidence()).extracting(MysteryEvidenceVerdict::getAccepted).containsExactly(true, false);
    }

    @Test
    void 묶음은_같은_인물의_서로_다른_말_두_개여야_하고_낱개와_겹칠_수_없다() {
        SessionEvent gardener = saved(play.note(saved(play.ask(40L, 50L)).getId()));
        SessionEvent cook = saved(play.note(saved(play.ask(41L, 50L)).getId()));
        solveStage1And2();
        SessionEvent gardener2 = saved(play.note(saved(play.ask(40L, 50L)).getId()));
        saved(play.report("정원"));
        saved(play.report("정원"));
        Long g = gardener.getId();

        assertError(() -> play.deduce(List.of(301L), List.of(3L), null, List.of(List.of(g, cook.getId())), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION); // 다른 인물
        assertError(() -> play.deduce(List.of(301L), List.of(3L), null, List.of(List.of(g, g)), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION); // 같은 말 두 번
        assertError(() -> play.deduce(List.of(301L), List.of(3L), null, List.of(List.of(g)), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION); // 하나만
        assertError(() -> play.deduce(List.of(301L), null, List.of(g), List.of(List.of(g, gardener2.getId())), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION); // 낱개와 겹침
        assertError(() -> play.deduce(List.of(301L), List.of(3L, 1L), null, List.of(List.of(g, gardener2.getId())), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION); // 칸 수 (3칸)
        assertThat(session.isPlaying()).isTrue();
    }

    /** 범인은 맞히고 증거는 틀려 증거 부족으로 끝낸다 (장갑은 아직 못 찾은 채) */
    private SessionEvent finishInsufficient() {
        solveStage1And2();
        saved(play.report("정원")); // 발자국
        return saved(play.deduce(List.of(301L), List.of(1L, 2L), null, NOW));
    }

    @Test
    void 증거_부족이면_같은_판에서_마지막_추리를_한_번_더_하고_첫_결과는_남는다() {
        SessionEvent note = saved(play.note(saved(play.ask(40L, 50L)).getId())); // 1단계에서만 들을 수 있는 말
        SessionEvent first = finishInsufficient();
        assertThat(play.view().getEnding().getCanRetry()).isTrue();

        play.retry();

        assertThat(session.isPlaying()).isTrue();
        assertThat(session.getCurrentStage()).isEqualTo(3);
        assertThat(session.getFirstEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
        assertThat(session.getFirstFinishedAt()).isEqualTo(NOW);
        assertThat(session.getEndingKind()).isNull();
        MysterySessionResponse view = play.view();
        assertThat(view.getEnding()).isNull();
        assertThat(view.getRetried()).isTrue();
        assertThat(view.getClues()).extracting("name").containsExactly("일정표", "발자국"); // 모은 것은 그대로
        assertThat(play.entry(first).getLine()).isEqualTo(MysteryPlay.RETRY_LINE);

        // 증거를 더 모아 다시 지목
        saved(play.report("정원")); // 장갑
        SessionEvent again = saved(play.deduce(List.of(301L), List.of(3L), List.of(note.getId()), NOW.plusMinutes(5)));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.TRUE);
        assertThat(session.getFinishedAt()).isEqualTo(NOW.plusMinutes(5));
        assertThat(session.getFirstEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
        assertThat(play.view().getEnding().getRetried()).isTrue();
        assertThat(play.view().getEnding().getCanRetry()).isFalse();
        assertThat(play.view().getEnding().getEvidence()).extracting(MysteryEvidenceVerdict::getAccepted)
                .containsExactly(true, true); // 두 번째 지목의 증거
        assertThat(play.entry(again).getLine()).isNull(); // 두 번째 지목은 엔딩으로 알린다
    }

    @Test
    void 재도전은_한_번뿐이고_증거_부족일_때만_된다() {
        finishInsufficient();
        play.retry();
        assertError(play::retry, ErrorCode.MYSTERY_RETRY_NOT_AVAILABLE); // 진행 중

        saved(play.deduce(List.of(301L), List.of(1L, 2L), null, NOW)); // 또 증거 부족

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
        assertThat(play.view().getEnding().getCanRetry()).isFalse();
        assertError(play::retry, ErrorCode.MYSTERY_RETRY_NOT_AVAILABLE);
    }

    @Test
    void 진실이나_누명_엔딩은_재도전할_수_없다() {
        solveStage1And2();
        saved(play.deduce(List.of(302L), List.of(1L), List.of(saved(play.note(saved(play.ask(41L, 50L)).getId())).getId()), NOW));

        assertThat(play.view().getEnding().getCanRetry()).isFalse();
        assertError(play::retry, ErrorCode.MYSTERY_RETRY_NOT_AVAILABLE);
    }

    @Test
    void 진실_엔딩에는_낸_증거가_모두_인정됐다고_나온다() {
        SessionEvent note = saved(play.note(saved(play.ask(40L, 50L)).getId()));
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원"));

        saved(play.deduce(List.of(301L), List.of(3L), List.of(note.getId()), NOW));

        assertThat(play.view().getEnding().getEvidence()).extracting(MysteryEvidenceVerdict::getAccepted)
                .containsExactly(true, true);
    }

    @Test
    void 같은_근거를_두_번_내면_두_번째는_인정되지_않았다고_나온다() {
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원"));

        saved(play.deduce(List.of(301L), List.of(3L, 3L), null, NOW));

        assertThat(play.view().getEnding().getEvidence()).extracting(MysteryEvidenceVerdict::getAccepted)
                .containsExactly(true, false);
    }

    @Test
    void 누명_엔딩에서는_증거의_정오를_알려_주지_않는다() {
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원"));

        saved(play.deduce(List.of(302L), List.of(3L, 1L), null, NOW));

        assertThat(play.view().getEnding().getEvidence()).isEmpty();
    }

    @Test
    void 살펴볼_곳은_안_살펴봄_더_있음_다_봄으로_보이고_다음_단계에_새로_열린_곳을_알린다() {
        assertThat(play.view().getPlaces()).extracting(MysteryPlaceResponse::getName, MysteryPlaceResponse::getState,
                MysteryPlaceResponse::getFresh).containsExactly(
                tuple("정원", PlaceState.UNVISITED, false), tuple("부엌", PlaceState.UNVISITED, false));

        saved(play.report("정원"));
        assertThat(play.view().getPlaces()).extracting(MysteryPlaceResponse::getState)
                .containsExactly(PlaceState.DONE, PlaceState.UNVISITED); // 장갑은 2단계부터라 지금은 다 봄
        // 남은 단서의 이름 · 수는 내려가지 않는다
        assertThat(play.view().toString()).doesNotContain("장갑");

        saved(play.deduce(List.of(101L), null, null, NOW));
        assertThat(play.view().getPlaces()).extracting(MysteryPlaceResponse::getState)
                .containsExactly(PlaceState.MORE, PlaceState.UNVISITED); // 2단계에 장갑이 열림
        assertThat(play.view().getPlaces()).extracting(MysteryPlaceResponse::getFresh)
                .containsExactly(false, false); // 첫 단서가 1단계부터 열린 곳은 새 곳이 아니다

        saved(play.report("정원"));
        assertThat(play.view().getPlaces().get(0).getState()).isEqualTo(PlaceState.DONE);
    }

    @Test
    void 이번_단계에_처음_열린_곳은_살펴보기_전까지_새_곳으로_보인다() {
        List<MysteryClue> clues = new java.util.ArrayList<>(content.clues());
        clues.add(id(MysteryClue.found(1L, 6, "열쇠 구멍", "긁힌 자국", "서재", "긁혔어요.", 2), 6L));
        content = new CaseContent(content.mysteryCase(), content.stages(),
                content.stages().stream().flatMap(st -> content.options(st).stream()).toList(),
                List.of(MysteryStageEvidence.of(30L, 3L), MysteryStageEvidence.of(30L, 5L)),
                content.npcs(), clues, content.questions(), content.dialogues(), content.endings());
        play = new MysteryPlay(content, session, List.of());

        assertThat(play.view().getPlaces()).extracting(MysteryPlaceResponse::getName).containsExactly("정원", "부엌");
        saved(play.deduce(List.of(101L), null, null, NOW));
        MysteryPlaceResponse study = play.view().getPlaces().get(2);
        assertThat(study.getName()).isEqualTo("서재");
        assertThat(study.getFresh()).isTrue();

        saved(play.report("서재"));
        assertThat(play.view().getPlaces().get(2).getFresh()).isFalse();
    }

    @Test
    void 같은_증거를_두_번_내면_증거_부족() {
        solveStage1And2();
        saved(play.report("정원"));
        saved(play.report("정원"));

        saved(play.deduce(List.of(301L), List.of(3L, 3L), null, NOW));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.INSUFFICIENT);
    }

    @Test
    void 다른_사람을_지목하면_그_사람_전용_누명_엔딩() {
        solveStage1And2();

        saved(play.deduce(List.of(302L), List.of(1L), List.of(saved(play.note(saved(play.ask(41L, 50L)).getId())).getId()), NOW));

        assertThat(session.getEndingKind()).isEqualTo(EndingKind.WRONGFUL);
        assertThat(session.getEndingId()).isEqualTo(73L);
        assertThat(play.view().getEnding().getTitle()).isEqualTo("요리사의 누명");
    }

    @Test
    void 걸린_시간은_줄지_않고_시작부터_지금까지를_넘지_않는다() {
        ReflectionTestUtils.setField(session, "createdAt", NOW.minusMinutes(10));

        session.recordElapsed(60_000, NOW);
        session.recordElapsed(30_000, NOW);
        assertThat(session.getElapsedMs()).isEqualTo(60_000);

        session.recordElapsed(3_600_000, NOW);
        assertThat(session.getElapsedMs()).isEqualTo(600_000);
    }
}
