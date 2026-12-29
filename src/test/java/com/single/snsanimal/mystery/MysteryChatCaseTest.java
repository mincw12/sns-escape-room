package com.single.snsanimal.mystery;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.dto.MysteryLogEntry;
import com.single.snsanimal.mystery.dto.MysteryNpcResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 1대1 대화 방식 사건 (V28, PLAN.md 6-8). 실제 사건 대신 만든 가짜 예시 '사라진 화분'.
 * 단서: 1 의뢰 · 2 현장 사진 (처음부터) / 3 영상 (배달원에게 물음, 2 가 있어야) / 4 녹음 (이웃에게 3 을 보여 줌) /
 * 5 시각 대조 (3 + 4 맞대 보기) / 6 출입 기록 (4 를 얻으면 모두에게 보낸 질문의 관리인 답) / 7 끈 사진 (관리인에게 2 를 다시 보여 줌, 5 또는 6 이 있어야) /
 * 8 히든 자료. 지목: 5 를 얻으면 열림, 하루 2번, 세 칸 (범인 · 증거 · 이유 + 증거)
 */
class MysteryChatCaseTest {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 29, 21, 0);

    CaseContent content;
    PlaySession session;
    MysteryPlay play;
    long nextEventId = 1000;

    @BeforeEach
    void setUp() {
        MysteryCase c = id(MysteryCase.of(9L, "사라진 화분", "화분이 사라졌다.", "뮤즈", "별다른 게 없어요.", true), 1L);
        c.updateChat(true, 6L, "화분의 이름은?", List.of("초록이"));
        List<MysteryNpc> npcs = List.of(
                id(MysteryNpc.of(1L, 1, "관리인", null, "글쎄요."), 40L),
                id(MysteryNpc.of(1L, 2, "이웃", null, "몰라요."), 41L),
                id(MysteryNpc.of(1L, 3, "배달원", null, "바빠서요."), 42L));
        List<MysteryClue> clues = List.of(
                id(MysteryClue.initial(1L, 1, "의뢰", "화분을 찾아 주세요"), 1L),
                id(MysteryClue.initial(1L, 2, "현장 사진", "빈 받침대"), 2L),
                id(MysteryClue.given(1L, 3, "영상", "누군가 들어갔다"), 3L),
                id(MysteryClue.given(1L, 4, "녹음", "다투는 소리"), 4L),
                id(MysteryClue.given(1L, 5, "시각 대조", "영상과 녹음의 시각이 맞다"), 5L),
                id(MysteryClue.given(1L, 6, "출입 기록", "그 시각 밖에 있었다"), 6L),
                id(MysteryClue.given(1L, 7, "끈 사진", "관리인의 가방끈"), 7L),
                id(MysteryClue.hiddenNote(1L, 8, "화분 이름표", "글자가 반쯤 지워졌다"), 8L));
        List<MysteryQuestion> questions = List.of(
                id(MysteryQuestion.of(1L, 1, "그날 뭘 봤어요?", 1, List.of()), 50L),
                id(MysteryQuestion.of(1L, 2, "어디 있었어요?", 1, List.of()), 51L),
                id(MysteryQuestion.of(1L, 3, "다섯 시 뒤 어디 있었나요?", 1, List.of()).asBroadcast(4L), 52L));
        List<MysteryDialogue> dialogues = List.of(
                id(MysteryDialogue.toQuestion(42L, 50L, 1, "영상을 찍었어요.", null).giving(3L).requiring(List.of(Set.of(2L))), 60L),
                id(MysteryDialogue.toQuestion(41L, 51L, 1, "집에 있었어요.", null), 61L),
                id(MysteryDialogue.toClue(41L, 3L, 1, "녹음이 있어요.").giving(4L), 62L),
                id(MysteryDialogue.toClue(40L, 2L, 1, "그냥 사진이네요."), 63L),
                id(MysteryDialogue.toClue(40L, 2L, 1, "그 끈, 제 거예요.").giving(7L)
                        .requiring(List.of(Set.of(5L), Set.of(6L))), 64L),
                id(MysteryDialogue.toQuestion(40L, 52L, 1, "기록을 보낼게요.", null).giving(6L), 65L),
                id(MysteryDialogue.toQuestion(41L, 52L, 1, "집이요.", null), 66L),
                id(MysteryDialogue.toQuestion(41L, 51L, 1, "사실은 녹음하러 나갔어요.", null).requiring(List.of(Set.of(4L))), 67L),
                id(MysteryDialogue.toClue(42L, 2L, 1, "영상에도 같은 사진이 찍혔네요.").requiring(List.of(Set.of(3L))), 68L));
        MysteryStage s1 = id(MysteryStage.of(1L, 1, "최종 지목", "가져간 사람은?", false, 0, null).asSlot(1, 5L, 2), 10L);
        MysteryStage s2 = id(MysteryStage.of(1L, 1, "최종 지목", "그 사람이 거기 있었다는 증거는?", false, 1, null).asSlot(2, 5L, 2), 11L);
        MysteryStage s3 = id(MysteryStage.of(1L, 1, "최종 지목", "왜 그날이었나?", false, 1, null).asSlot(3, 5L, 2), 12L);
        List<MysteryOption> options = List.of(
                id(MysteryOption.of(10L, 1, "관리인", true), 101L), id(MysteryOption.of(10L, 2, "이웃", false), 102L),
                id(MysteryOption.of(12L, 1, "들키지 않으려고", true), 121L), id(MysteryOption.of(12L, 2, "팔려고", false), 122L));
        List<MysteryStageEvidence> evidence = List.of(MysteryStageEvidence.of(11L, 7L),
                MysteryStageEvidence.of(12L, 5L), MysteryStageEvidence.of(12L, 6L));
        List<MysteryEnding> endings = List.of(
                id(MysteryEnding.of(1L, EndingKind.TRUE, null, "돌아온 화분", "관리인이 털어놓았다."), 70L),
                id(MysteryEnding.of(1L, EndingKind.HIDDEN, null, "이름표", "화분에게도 이름이 있었다."), 71L));
        List<MysteryCombination> combinations = List.of(
                id(MysteryCombination.of(1L, 4L, 3L, 5L, "두 시각이 똑같아요."), 80L),
                id(MysteryCombination.of(1L, 2L, 3L, null, "받침대 모양이 영상 속과 같아요."), 81L)); // 단서 없이 문구만 (V33)
        content = new CaseContent(c, List.of(s3, s1, s2), options, evidence, npcs, clues, questions, dialogues, endings,
                null, combinations);
        session = id(PlaySession.start(1L, 7L), 500L);
        play = new MysteryPlay(content, session, List.of(), NOW.toLocalDate());
    }

    private static <T> T id(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private SessionEvent saved(SessionEvent event) {
        id(event, nextEventId++);
        play.append(event);
        return event;
    }

    private void assertError(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(code);
    }

    private List<String> clueNames() {
        return play.view().getClues().stream().map(cl -> cl.getName()).toList();
    }

    /** 영상(3) → 녹음(4) → 시각 대조(5). 녹음을 얻는 순간 모두에게 보낸 질문으로 출입 기록(6)도 생긴다 */
    private void gatherUntilCompare() {
        saved(play.ask(42L, 50L));
        saved(play.show(41L, 3L, null));
        saved(play.compare(3L, 4L));
    }

    private static MysteryPlay.SlotAnswer slot(List<Long> options, List<Long> clues) {
        return new MysteryPlay.SlotAnswer(options, clues);
    }

    private static final List<MysteryPlay.SlotAnswer> RIGHT = List.of(
            slot(List.of(101L), List.of()), slot(List.of(), List.of(7L)), slot(List.of(121L), List.of(6L)));

    @Test
    void 처음에는_인물마다_지금_물을_수_있는_질문만_보인다() {
        MysterySessionResponse view = play.view();

        assertThat(view.getChatMode()).isTrue();
        assertThat(view.getNpcs()).extracting(MysteryNpcResponse::getQuestionIds)
                .containsExactly(List.of(), List.of(51L), List.of(50L));
        assertThat(view.getQuestions()).extracting("text").containsExactly("그날 뭘 봤어요?", "어디 있었어요?");
        assertThat(view.getClues()).extracting("name").containsExactly("의뢰", "현장 사진");
        assertThat(view.getBroadcasts()).isEmpty();
        assertThat(view.getMemo().getOpen()).isFalse();
        assertThat(view.getAccusation().getOpen()).isFalse();
        assertThat(view.getAccusation().getSlots()).isEmpty(); // 열리기 전에는 칸을 보내지 않는다
        assertThat(view.getAccusation().getRemainingToday()).isEqualTo(2);
        assertThat(view.getHidden()).isNull();
        assertThat(view.getStages()).isEmpty();
        assertThat(view.toString()).doesNotContain("끈 사진", "그 끈, 제 거예요", "초록이", "화분의 이름은");
    }

    @Test
    void 말을_들으면_단서가_바로_수첩에_들어가고_두_번째는_새로_주지_않는다() {
        SessionEvent first = saved(play.ask(42L, 50L));
        MysteryLogEntry entry = play.entry(first);

        assertThat(first.getGainedClueId()).isEqualTo(3L);
        assertThat(entry.getLine()).isEqualTo("영상을 찍었어요.");
        assertThat(entry.getGained()).isEqualTo("영상");
        assertThat(clueNames()).contains("영상");
        assertThat(saved(play.ask(42L, 50L)).getGainedClueId()).isNull();
    }

    @Test
    void 대화_방식에서는_그_인물에게_열린_말이_없는_질문과_모두에게_보내는_질문을_고를_수_없다() {
        assertError(() -> play.ask(40L, 51L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        assertError(() -> play.ask(40L, 52L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
    }

    @Test
    void 맞대_보기는_정해_둔_짝이면_새_단서_아니면_별다른_게_없다() {
        saved(play.ask(42L, 50L));
        saved(play.show(41L, 3L, null));

        SessionEvent miss = saved(play.compare(1L, 2L));
        assertThat(miss.getGainedClueId()).isNull();
        assertThat(play.entry(miss).getLine()).isEqualTo("별다른 게 없어요.");
        assertThat(play.entry(miss).getPlain()).isTrue();

        SessionEvent hit = saved(play.compare(4L, 3L)); // 순서 상관없이
        assertThat(hit.getGainedClueId()).isEqualTo(5L);
        assertThat(play.entry(hit).getLine()).isEqualTo("두 시각이 똑같아요.");
        assertThat(play.entry(hit).getGained()).isEqualTo("시각 대조");
        assertThat(play.entry(hit).getPrompt()).isEqualTo("영상 ↔ 녹음");

        assertError(() -> play.compare(3L, 3L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        assertError(() -> play.compare(3L, 7L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE); // 갖지 않은 단서
    }

    @Test
    void 이미_물은_질문과_보여_준_단서의_답이_바뀌면_알리고_다시_하면_지운다() {
        saved(play.ask(41L, 51L)); // "집에 있었어요."
        saved(play.show(40L, 2L, null)); // "그냥 사진이네요."
        assertThat(npcView(41L).getChangedQuestionIds()).isEmpty();
        assertThat(npcView(40L).getChangedClueIds()).isEmpty();

        gatherUntilCompare(); // 녹음(4) · 시각 대조(5): 둘 다 다른 말이 열린다
        assertThat(npcView(41L).getChangedQuestionIds()).containsExactly(51L);
        assertThat(npcView(40L).getChangedClueIds()).containsExactly(2L);
        assertThat(npcView(42L).getChangedQuestionIds()).isEmpty(); // 물은 질문의 말이 그대로면 아니다

        assertThat(play.entry(saved(play.ask(41L, 51L))).getLine()).isEqualTo("사실은 녹음하러 나갔어요.");
        assertThat(play.entry(saved(play.show(40L, 2L, null))).getLine()).isEqualTo("그 끈, 제 거예요.");
        assertThat(npcView(41L).getChangedQuestionIds()).isEmpty();
        assertThat(npcView(40L).getChangedClueIds()).isEmpty();
    }

    @Test
    void 기본_반응이던_단서도_새_대사가_열리면_해당_인물에게만_표시한다() {
        assertThat(saved(play.show(42L, 2L, null)).getDialogueId()).isNull();
        saved(play.show(41L, 2L, null));
        assertThat(npcView(42L).getChangedClueIds()).isEmpty();

        saved(play.ask(42L, 50L)); // 영상(3)을 얻으면서 사진(2)을 다시 보여 줄 수 있다
        assertThat(npcView(42L).getChangedClueIds()).containsExactly(2L);
        assertThat(npcView(41L).getChangedClueIds()).isEmpty();
        assertThat(play.view().toString()).doesNotContain("영상에도 같은 사진이 찍혔네요.");

        assertThat(saved(play.show(42L, 2L, null)).getDialogueId()).isEqualTo(68L);
        assertThat(npcView(42L).getChangedClueIds()).isEmpty();
    }

    private MysteryNpcResponse npcView(Long npcId) {
        return play.view().getNpcs().stream().filter(n -> n.getId() == npcId).findFirst().orElseThrow();
    }

    @Test
    void 기본_말이_여러_줄이면_단서마다_정해진_줄이_나온다() {
        content.npcs().get(2).update(3, "배달원", null, "바빠서요.\n지금 배달 중이라서요."); // V34
        SessionEvent one = saved(play.show(42L, 1L, null));
        SessionEvent two = saved(play.show(42L, 2L, null));
        SessionEvent again = saved(play.show(42L, 1L, null));

        assertThat(play.entry(one).getLine()).isEqualTo("지금 배달 중이라서요."); // 단서 id 1 → 둘째 줄
        assertThat(play.entry(two).getLine()).isEqualTo("바빠서요.");
        assertThat(play.entry(again).getLine()).isEqualTo(play.entry(one).getLine()); // 같은 것을 다시 보여 주면 같은 말
        assertThat(play.entry(one).getPlain()).isTrue();
    }

    @Test
    void 관련_있는_짝은_새_단서_없이_추리_문구만_준다() {
        saved(play.ask(42L, 50L)); // 영상(3)
        SessionEvent hint = saved(play.compare(3L, 2L));

        assertThat(hint.getGainedClueId()).isNull();
        assertThat(play.entry(hint).getLine()).isEqualTo("받침대 모양이 영상 속과 같아요.");
        assertThat(play.entry(hint).getPlain()).isFalse();
        assertThat(play.entry(hint).getCorrect()).isTrue();
        assertThat(play.entry(hint).getGained()).isNull();
    }

    @Test
    void 칸을_여는_단서를_얻기_전에는_그_칸의_보기를_보내지_않고_지목도_막는다() {
        content.slots(1).get(2).asSlot(3, 7L, 2); // 셋째 칸은 끈 사진(7)을 얻어야 (V33)
        gatherUntilCompare();

        var slots = play.view().getAccusation().getSlots();
        assertThat(slots).extracting("locked").containsExactly(false, false, true);
        assertThat(slots.get(2).getOptions()).isEmpty();
        assertThat(slots.get(2).getEvidenceCount()).isZero();
        assertThat(slots.get(2).getQuestion()).isEqualTo("왜 그날이었나?");
        assertError(() -> play.accuse(RIGHT, NOW), ErrorCode.MYSTERY_ACCUSATION_LOCKED);

        saved(play.show(40L, 2L, null)); // 끈 사진(7)
        assertThat(play.view().getAccusation().getSlots()).extracting("locked").containsOnly(false);
        assertThat(play.view().getAccusation().getSlots().get(2).getOptions()).hasSize(2);
        assertThat(saved(play.accuse(RIGHT, NOW)).getCorrect()).isTrue();
    }

    @Test
    void 여는_단서를_얻으면_모두에게_보낸_질문의_답이_한꺼번에_오고_답이_주는_단서도_생긴다() {
        saved(play.ask(42L, 50L));
        saved(play.show(41L, 3L, null)); // 녹음(4) → 모두에게 보낸 질문

        MysterySessionResponse view = play.view();
        assertThat(view.getBroadcasts()).hasSize(1);
        assertThat(view.getBroadcasts().get(0).getQuestion()).isEqualTo("다섯 시 뒤 어디 있었나요?");
        assertThat(view.getBroadcasts().get(0).getReplies()).extracting("speaker", "line")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("관리인", "기록을 보낼게요."),
                        org.assertj.core.groups.Tuple.tuple("이웃", "집이요."));
        assertThat(clueNames()).contains("출입 기록");
    }

    @Test
    void 조건을_채우면_같은_단서에_다른_말을_하고_새_단서를_준다() {
        assertThat(play.entry(saved(play.show(40L, 2L, null))).getLine()).isEqualTo("그냥 사진이네요.");

        gatherUntilCompare();
        SessionEvent again = saved(play.show(40L, 2L, null));
        assertThat(play.entry(again).getLine()).isEqualTo("그 끈, 제 거예요.");
        assertThat(again.getGainedClueId()).isEqualTo(7L);
    }

    @Test
    void 의심_메모는_여는_단서를_얻은_뒤_한_번만() {
        assertError(() -> play.memo(41L), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
        saved(play.ask(42L, 50L));
        saved(play.show(41L, 3L, null)); // 출입 기록(6) = 메모를 여는 단서
        assertThat(play.view().getMemo().getOpen()).isTrue();

        saved(play.memo(41L));
        assertThat(play.view().getMemo().getDone()).isTrue();
        assertThat(play.view().getMemo().getNpcId()).isEqualTo(41L);
        assertThat(play.view().getMemo().getOpen()).isFalse();
        assertError(() -> play.memo(null), ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);
    }

    @Test
    void 지목은_여는_단서가_있어야_하고_틀리면_맞은_칸_수만_알린다() {
        assertError(() -> play.accuse(RIGHT, NOW), ErrorCode.MYSTERY_ACCUSATION_LOCKED);
        gatherUntilCompare();
        assertThat(play.view().getAccusation().getSlots()).hasSize(3);

        SessionEvent wrong = saved(play.accuse(List.of(
                slot(List.of(102L), List.of()), slot(List.of(), List.of(5L)), slot(List.of(121L), List.of(6L))), NOW));
        MysteryLogEntry entry = play.entry(wrong);

        assertThat(wrong.getCorrect()).isFalse();
        assertThat(entry.getScore()).isEqualTo(1);
        assertThat(entry.getTotal()).isEqualTo(3);
        assertThat(session.isPlaying()).isTrue();
        assertThat(play.view().getAccusation().getLastScore()).isEqualTo(1);
        assertThat(play.view().getAccusation().getRemainingToday()).isEqualTo(1);
    }

    @Test
    void 지목은_서울_날짜로_하루_횟수만큼이고_다음_날_다시_된다() {
        gatherUntilCompare();
        List<MysteryPlay.SlotAnswer> wrong = List.of(
                slot(List.of(102L), List.of()), slot(List.of(), List.of(5L)), slot(List.of(122L), List.of(5L)));
        saved(play.accuse(wrong, NOW));
        saved(play.accuse(wrong, NOW.plusHours(1)));

        assertError(() -> play.accuse(wrong, NOW.plusHours(2)), ErrorCode.MYSTERY_ACCUSATION_LIMIT);
        assertThat(play.view().getAccusation().getRemainingToday()).isZero();
        saved(play.accuse(wrong, NOW.plusDays(1)));
    }

    @Test
    void 모든_칸이_맞으면_진실_엔딩으로_끝난다() {
        gatherUntilCompare();
        saved(play.show(40L, 2L, null)); // 끈 사진(7)

        SessionEvent right = saved(play.accuse(RIGHT, NOW));

        assertThat(right.getCorrect()).isTrue();
        assertThat(right.getScore()).isEqualTo(3);
        assertThat(session.getEndingKind()).isEqualTo(EndingKind.TRUE);
        assertThat(play.view().getEnding().getTitle()).isEqualTo("돌아온 화분");
        assertThat(play.view().getAccusation().getOpen()).isFalse();
    }

    @Test
    void 칸_수나_증거_수가_틀리면_형식_오류이고_옛_추리로는_낼_수_없다() {
        gatherUntilCompare();
        assertError(() -> play.accuse(RIGHT.subList(0, 2), NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertError(() -> play.accuse(List.of(slot(List.of(101L), List.of(5L)), RIGHT.get(1), RIGHT.get(2)), NOW),
                ErrorCode.MYSTERY_INVALID_DEDUCTION);
        assertError(() -> play.deduce(List.of(101L), null, null, NOW), ErrorCode.MYSTERY_INVALID_DEDUCTION);
    }

    @Test
    void 히든_문제는_진실_엔딩_뒤에_열고_허용_답을_정규화해서_비교한다() {
        assertError(() -> play.openHidden(), ErrorCode.MYSTERY_HIDDEN_LOCKED);
        gatherUntilCompare();
        saved(play.show(40L, 2L, null));
        saved(play.accuse(RIGHT, NOW));
        assertThat(play.view().getHidden().getOpened()).isFalse();
        assertThat(play.view().getHidden().getQuestion()).isNull();
        assertError(() -> play.solveHidden("초록이"), ErrorCode.MYSTERY_HIDDEN_LOCKED);

        saved(play.openHidden());
        assertThat(play.view().getHidden().getQuestion()).isEqualTo("화분의 이름은?");
        assertThat(clueNames()).contains("화분 이름표");
        assertError(() -> play.openHidden(), ErrorCode.MYSTERY_HIDDEN_LOCKED);

        assertThat(saved(play.solveHidden("파랑이")).getCorrect()).isFalse();
        assertThat(play.view().getHidden().getSolved()).isFalse();
        assertThat(saved(play.solveHidden(" 초록 이. ")).getCorrect()).isTrue();
        assertThat(play.view().getHidden().getSolved()).isTrue();
        assertThat(play.view().getHidden().getEndingTitle()).isEqualTo("이름표");
    }

    // ---------------------------------------------------------------- 그림 (V30)

    private List<String> imageKeys() {
        return play.view().getImages().stream().map(i -> i.getKey()).toList();
    }

    @Test
    void 그림은_보이는_때가_되어야_판에_실린다() {
        content.clues().stream().filter(c -> c.getId() == 3L).findFirst().orElseThrow().withKey("video");
        content.withImages(List.of(
                new CaseImage(901L, "map", ImageReveal.ALWAYS, null, "약도", List.of()),
                new CaseImage(902L, "video-still", ImageReveal.CLUE, "video", "영상 한 장면",
                        List.of(new com.single.snsanimal.mystery.dto.MysteryImageOverlay("TEXT", 0.9, 0.1, null, null, "05:11", null))),
                new CaseImage(903L, "drawer", ImageReveal.ENDING, null, "서랍장", List.of()),
                new CaseImage(904L, "slate", ImageReveal.HIDDEN, null, "석판 한 줄", List.of()),
                new CaseImage(905L, "desk", ImageReveal.SOLVED, null, "책상", List.of())));

        assertThat(imageKeys()).containsExactly("map");
        saved(play.ask(42L, 50L)); // 영상(3)
        assertThat(imageKeys()).containsExactly("map", "video-still");
        assertThat(play.view().getImages().get(1).getClueId()).isEqualTo(3L);
        assertThat(play.view().getImages().get(1).getOverlays().get(0).getText()).isEqualTo("05:11");

        saved(play.show(41L, 3L, null));
        saved(play.compare(3L, 4L));
        saved(play.show(40L, 2L, null));
        saved(play.accuse(RIGHT, NOW));
        assertThat(imageKeys()).containsExactly("map", "video-still", "drawer");
        saved(play.openHidden());
        assertThat(imageKeys()).containsExactly("map", "video-still", "drawer", "slate");
        saved(play.solveHidden("초록이"));
        assertThat(imageKeys()).containsExactly("map", "video-still", "drawer", "slate", "desk");
    }
}
