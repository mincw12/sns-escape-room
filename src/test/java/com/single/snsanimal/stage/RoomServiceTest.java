package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.InventoryItemResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    /** 테스트의 "지금" = 10:30 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 10, 30);

    @Mock org.springframework.context.ApplicationEventPublisher events;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock StageRepository stageRepository;
    @Mock StageAnswerRepository stageAnswerRepository;
    @Mock AnswerAttemptRepository answerAttemptRepository;
    @Mock StageHintRepository stageHintRepository;
    @Mock StageDialogueLineRepository stageDialogueLineRepository;
    @Mock StageImageRepository stageImageRepository;
    @Mock InventoryService inventoryService;
    @Mock StageWordRepository stageWordRepository;

    RoomService roomService;
    Member member;
    Stage first;
    Stage second;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);
        roomService = new RoomService(stageProgressRepository, stageRepository, stageAnswerRepository,
                answerAttemptRepository, stageHintRepository, stageDialogueLineRepository, stageImageRepository, inventoryService, stageWordRepository, clock, events);
        member = Member.signup("user1", "user1@test.com", "hash", "user1");
        ReflectionTestUtils.setField(member, "id", 1L);
        first = stage(1L, 1, StageType.TUTORIAL);
        second = stage(2L, 2, StageType.TURTLE_SOUP);
    }

    private static Stage stage(Long id, int no, StageType type) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "stageNo", no);
        ReflectionTestUtils.setField(stage, "partNo", 1);
        ReflectionTestUtils.setField(stage, "stageType", type);
        ReflectionTestUtils.setField(stage, "puzzle", "퍼즐 본문");
        return stage;
    }

    /** 1단계 진행 중. windowStartedAt = null 이면 아직 시도한 적 없음 */
    private StageProgress progress(LocalDateTime windowStartedAt) {
        StageProgress progress = StageProgress.start(member, first, NOW.minusDays(1));
        ReflectionTestUtils.setField(progress, "windowStartedAt", windowStartedAt);
        return progress;
    }

    private void givenLocked(StageProgress progress) {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        given(stageAnswerRepository.findAcceptedAnswers(1L)).willReturn(List.of("달빛", "moonlight"));
    }

    private void givenUsed(LocalDateTime windowStart, long used) {
        given(answerAttemptRepository.countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(1L, 1L, windowStart))
                .willReturn(used);
    }

    // ---------- 방 조회 ----------

    @Test
    void 지금_있는_방과_퍼즐과_남은_횟수를_돌려준다() {
        LocalDateTime windowStart = NOW.minusMinutes(20);
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(windowStart)));
        givenUsed(windowStart, 3);

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getStage().getStageNo()).isEqualTo(1);
        assertThat(room.getPuzzle()).isEqualTo("퍼즐 본문");
        assertThat(room.getAttempts().getRemaining()).isEqualTo(7);
        assertThat(room.getAttempts().getResetAt()).isEqualTo(windowStart.plusHours(1));
    }

    @Test
    void 구간이_끝났으면_조회할_때_횟수는_다시_10번() {
        given(stageProgressRepository.findInProgressWithStage(1L))
                .willReturn(Optional.of(progress(NOW.minusMinutes(61))));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getAttempts().getRemaining()).isEqualTo(10);
        assertThat(room.getAttempts().getResetAt()).isNull();
        verify(answerAttemptRepository, never())
                .countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(anyLong(), anyLong(), any());
    }

    @Test
    void 모든_방을_탈출했으면_빈_응답() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.empty());

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getStage()).isNull();
        assertThat(room.getPuzzle()).isNull();
        assertThat(room.getAttempts()).isNull();
    }

    // ---------- 정답 제출: 시도 구간 ----------

    @Test
    void 첫_시도가_구간을_시작한다() {
        StageProgress progress = progress(null);
        givenLocked(progress);

        AnswerResultResponse result = roomService.submit(1L, "햇빛");

        assertThat(result.getCorrect()).isFalse();
        assertThat(progress.getWindowStartedAt()).isEqualTo(NOW);
        assertThat(result.getAttempts().getRemaining()).isEqualTo(9);
        assertThat(result.getAttempts().getResetAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    void 같은_구간_안이면_남은_횟수에서_쓴다() {
        LocalDateTime windowStart = NOW.minusMinutes(50); // 9:40 시작, 3번 씀 → 10:30 에 다시
        StageProgress progress = progress(windowStart);
        givenLocked(progress);
        givenUsed(windowStart, 3);

        AnswerResultResponse result = roomService.submit(1L, "햇빛");

        assertThat(progress.getWindowStartedAt()).isEqualTo(windowStart); // 구간은 그대로
        assertThat(result.getAttempts().getRemaining()).isEqualTo(6);
        assertThat(result.getAttempts().getResetAt()).isEqualTo(windowStart.plusHours(1));
    }

    @Test
    void 열번을_다_쓰면_구간이_끝날_때까지_거절하고_기록하지_않는다() {
        LocalDateTime windowStart = NOW.minusMinutes(30);
        givenLocked(progress(windowStart));
        givenUsed(windowStart, 10);

        assertThatThrownBy(() -> roomService.submit(1L, "달빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ATTEMPTS_EXCEEDED);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 구간이_끝난_뒤의_첫_시도가_새_구간을_시작한다() {
        StageProgress progress = progress(NOW.minusMinutes(60)); // 정확히 1시간 지남 → 끝난 구간
        givenLocked(progress);

        AnswerResultResponse result = roomService.submit(1L, "햇빛");

        assertThat(progress.getWindowStartedAt()).isEqualTo(NOW);
        assertThat(result.getAttempts().getRemaining()).isEqualTo(9);
        verify(answerAttemptRepository, never())
                .countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(anyLong(), anyLong(), any());
    }

    @Test
    void 열번째_시도가_틀리면_남은_횟수_0() {
        LocalDateTime windowStart = NOW.minusMinutes(10);
        givenLocked(progress(windowStart));
        givenUsed(windowStart, 9);

        AnswerResultResponse result = roomService.submit(1L, "햇빛");

        assertThat(result.getAttempts().getRemaining()).isZero();
    }

    // ---------- 정답 제출: 정답 비교 ----------

    @Test
    void 공백과_대소문자를_무시하고_비교하고_원문을_기록한다() {
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        AnswerResultResponse result = roomService.submit(1L, " Moon Light ");

        assertThat(result.getCorrect()).isTrue();
        ArgumentCaptor<AnswerAttempt> attempt = ArgumentCaptor.forClass(AnswerAttempt.class);
        verify(answerAttemptRepository).save(attempt.capture());
        assertThat(attempt.getValue().getSubmitted()).isEqualTo(" Moon Light ");
        assertThat(attempt.getValue().isCorrect()).isTrue();
    }

    @Test
    void 끝에_마침표를_붙여도_정답이다() {
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        assertThat(roomService.submit(1L, "달빛.").getCorrect()).isTrue();
    }

    @Test
    void 정답_판정에는_필터_전용_단어를_쓰지_않는다() {
        // findAcceptedAnswers 는 필터 전용 단어를 빼고 돌려준다 → 필터 단어("달")를 내도 틀린 답
        givenLocked(progress(null));

        assertThat(roomService.submit(1L, "달").getCorrect()).isFalse();
        verify(stageAnswerRepository, never()).findAnswersByStageId(anyLong());
    }

    @Test
    void 틀린_답도_기록한다() {
        givenLocked(progress(null));

        roomService.submit(1L, "햇빛");

        ArgumentCaptor<AnswerAttempt> attempt = ArgumentCaptor.forClass(AnswerAttempt.class);
        verify(answerAttemptRepository).save(attempt.capture());
        assertThat(attempt.getValue().isCorrect()).isFalse();
    }

    @Test
    void 공백뿐인_입력은_횟수를_깎지_않고_거절한다() {
        assertThatThrownBy(() -> roomService.submit(1L, " 　 "))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(stageProgressRepository, never()).findInProgressForUpdate(anyLong());
    }

    @Test
    void 정답이_등록되지_않은_방이면_거절하고_기록하지_않는다() {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress(null)));
        given(stageAnswerRepository.findAcceptedAnswers(1L)).willReturn(List.of());

        assertThatThrownBy(() -> roomService.submit(1L, "달빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ANSWER_NOT_READY);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 진행_중인_방이_없으면_거절한다() {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.submit(1L, "달빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NO_ROOM_IN_PROGRESS);
    }

    // ---------- 정답 제출: 탈출 ----------

    @Test
    void 맞히면_지금_방을_탈출하고_다음_방에_들어간다() {
        StageProgress progress = progress(null);
        givenLocked(progress);
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        AnswerResultResponse result = roomService.submit(1L, "달빛");

        assertThat(result.getCorrect()).isTrue();
        assertThat(result.getAttempts()).isNull();
        assertThat(result.getNextStage().getStageNo()).isEqualTo(2);
        assertThat(progress.getStatus()).isEqualTo(StageProgressStatus.ESCAPED);
        assertThat(progress.getEscapedAt()).isEqualTo(NOW);

        // 탈출(UPDATE)을 먼저 flush 한 뒤 다음 방(INSERT) — 회원당 진행 중 방 하나 UNIQUE
        ArgumentCaptor<StageProgress> next = ArgumentCaptor.forClass(StageProgress.class);
        InOrder order = inOrder(stageProgressRepository);
        order.verify(stageProgressRepository).flush();
        order.verify(stageProgressRepository).save(next.capture());
        assertThat(next.getValue().getStage()).isSameAs(second);
        assertThat(next.getValue().isInProgress()).isTrue();
        assertThat(next.getValue().getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void 마지막_방을_맞히면_다음_방_없이_탈출만_한다() {
        StageProgress progress = progress(null);
        givenLocked(progress);
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.empty());

        AnswerResultResponse result = roomService.submit(1L, "달빛");

        assertThat(result.getCorrect()).isTrue();
        assertThat(result.getNextStage()).isNull();
        assertThat(progress.getStatus()).isEqualTo(StageProgressStatus.ESCAPED);
        verify(stageProgressRepository, never()).save(any());
    }

    @Test
    void 맞히면_탈출_이벤트를_알리고_틀리면_알리지_않는다() {
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.empty());

        roomService.submit(1L, "별빛");
        verify(events, never()).publishEvent(any(Object.class));

        roomService.submit(1L, "달빛");
        verify(events).publishEvent(new StageEscapedEvent(1L, 1, 1, true, NOW)); // 다음 방이 없음 = 그 부의 마지막 방
    }

    @Test
    void 맞히면_뮤즈의_풀었을_때_대사를_준다() {
        ReflectionTestUtils.setField(first, "museSolved", "정답이에요!");
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        AnswerResultResponse result = roomService.submit(1L, "달빛");

        assertThat(result.getMuseSolved()).isEqualTo("정답이에요!");
    }

    @Test
    void 맞히면_받은_보상을_알려_주고_틀리면_알려_주지_않는다() {
        InventoryItemResponse card = new InventoryItemResponse(1L, 1, 1, StageReward.Kind.CARD, "시침",
                ClockHand.HOUR, null);
        given(inventoryService.rewardOf(first)).willReturn(card);
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        assertThat(roomService.submit(1L, "달빛").getReward()).isSameAs(card);
    }

    @Test
    void 바다거북_스프를_맞히면_진상을_공개한다() {
        ReflectionTestUtils.setField(first, "stageType", StageType.TURTLE_SOUP);
        ReflectionTestUtils.setField(first, "truth", "여행객은 캠핑 참가자였다.");
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        assertThat(roomService.submit(1L, "달빛").getTruth()).isEqualTo("여행객은 캠핑 참가자였다.");
    }

    @Test
    void 틀리면_진상을_담지_않는다() {
        ReflectionTestUtils.setField(first, "stageType", StageType.TURTLE_SOUP);
        ReflectionTestUtils.setField(first, "truth", "여행객은 캠핑 참가자였다.");
        givenLocked(progress(null));

        assertThat(roomService.submit(1L, "별빛").getTruth()).isNull();
    }

    @Test
    void 바다거북_스프가_아닌_방은_진상이_없다() {
        ReflectionTestUtils.setField(first, "truth", "남아 있던 값");
        givenLocked(progress(null));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        assertThat(roomService.submit(1L, "달빛").getTruth()).isNull();
    }

    // ---------- 빈칸 정답 ----------

    private static StageAnswerRepository.BlankAnswer blank(int no, String answer) {
        return new StageAnswerRepository.BlankAnswer() {
            public int getBlankNo() { return no; }
            public String getAnswer() { return answer; }
        };
    }

    /** 1단계를 "{1}은 {2} 중이었다" 빈칸 방으로 */
    private StageProgress givenBlankRoom() {
        ReflectionTestUtils.setField(first, "answerTemplate", "{1}은 {2} 중이었다");
        StageProgress progress = progress(null);
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        given(stageAnswerRepository.findBlankAnswers(1L)).willReturn(List.of(
                blank(1, "여행객"), blank(1, "관광객"), blank(2, "캠핑"), blank(2, "캠핑대회")));
        return progress;
    }

    @Test
    void 빈칸_방은_모든_빈칸이_허용_표현이면_정답_띄어쓰기는_무시() {
        givenBlankRoom();
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        AnswerResultResponse result = roomService.submit(1L, null, List.of(" 관광객 ", "캠핑 대회"));

        assertThat(result.getCorrect()).isTrue();
        ArgumentCaptor<AnswerAttempt> saved = ArgumentCaptor.forClass(AnswerAttempt.class);
        verify(answerAttemptRepository).save(saved.capture());
        assertThat(saved.getValue().getSubmitted()).isEqualTo("관광객 / 캠핑 대회");
    }

    @Test
    void 빈칸_하나라도_틀리면_오답이고_횟수를_쓴다() {
        givenBlankRoom();

        AnswerResultResponse result = roomService.submit(1L, null, List.of("여행객", "등산"));

        assertThat(result.getCorrect()).isFalse();
        assertThat(result.getAttempts().getRemaining()).isEqualTo(9);
        verify(answerAttemptRepository).save(any());
    }

    @Test
    void 빈칸_수가_다르거나_빈_칸이_있으면_횟수를_깎지_않고_거절한다() {
        ReflectionTestUtils.setField(first, "answerTemplate", "{1}은 {2} 중이었다");
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress(null)));

        assertThatThrownBy(() -> roomService.submit(1L, null, List.of("여행객")))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> roomService.submit(1L, null, List.of("여행객", " ")))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> roomService.submit(1L, "여행객은 캠핑 중이었다", null)) // 빈칸 방에 한 줄로 냄
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 허용_표현이_없는_빈칸이_있으면_정답_미등록() {
        ReflectionTestUtils.setField(first, "answerTemplate", "{1}은 {2} 중이었다");
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress(null)));
        given(stageAnswerRepository.findBlankAnswers(1L)).willReturn(List.of(blank(1, "여행객")));

        assertThatThrownBy(() -> roomService.submit(1L, null, List.of("여행객", "캠핑")))
                .extracting("errorCode").isEqualTo(ErrorCode.ANSWER_NOT_READY);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 방_조회에_그_방의_7단계_단어를_담는다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));
        given(stageWordRepository.findByStage(1L)).willReturn(List.of(StageWord.of(first, 1, "ALPHA", 4.0)));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getWords()).singleElement().satisfies(w -> {
            assertThat(w.getWord()).isEqualTo("ALPHA");
            assertThat(w.getAngle()).isEqualTo(4.0);
        });
    }

    @Test
    void 방_조회에_빈칸_문장을_담는다() {
        ReflectionTestUtils.setField(first, "answerTemplate", "{1}은 {2} 중이었다");
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        assertThat(roomService.currentRoom(1L).getAnswerTemplate()).isEqualTo("{1}은 {2} 중이었다");
    }

    @Test
    void 틀리면_보상이_없다() {
        givenLocked(progress(null));

        assertThat(roomService.submit(1L, "햇빛").getReward()).isNull();
        verify(inventoryService, never()).rewardOf(any());
    }

    @Test
    void 방_조회에는_풀었을_때_대사와_진상을_담지_않는다() {
        ReflectionTestUtils.setField(first, "museSolved", "정답이에요!");
        ReflectionTestUtils.setField(first, "truth", "진상");
        ReflectionTestUtils.setField(first, "museIntro", "어서 오세요");
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getMuseIntro()).isEqualTo("어서 오세요");
        assertThat(room.toString()).doesNotContain("정답이에요!", "진상");
    }

    // ---------- 튜토리얼: 대화를 끝내야 정답을 낼 수 있다 ----------

    private static StageDialogueLine line(Stage stage, int step, StageDialogueLine.Kind kind, String text) {
        return StageDialogueLine.of(stage, step, kind, 0, text);
    }

    @Test
    void 튜토리얼_대화를_끝내지_않으면_정답을_거절하고_기록하지_않는다() {
        givenLocked(progress(null)); // dialogueStep = 0
        given(stageDialogueLineRepository.findByStage(1L)).willReturn(List.of(
                line(first, 0, StageDialogueLine.Kind.MUSE, "안녕하세요"),
                line(first, 0, StageDialogueLine.Kind.REPLY, "안녕"),
                line(first, 1, StageDialogueLine.Kind.MUSE, "정답은 달빛이에요")));

        assertThatThrownBy(() -> roomService.submit(1L, "달빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TUTORIAL_NOT_FINISHED);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 튜토리얼_대화를_끝냈으면_정답을_낼_수_있다() {
        StageProgress progress = progress(null);
        progress.advanceDialogue(); // 마지막 단계(1)
        givenLocked(progress);
        given(stageDialogueLineRepository.findByStage(1L)).willReturn(List.of(
                line(first, 0, StageDialogueLine.Kind.MUSE, "안녕하세요"),
                line(first, 0, StageDialogueLine.Kind.REPLY, "안녕"),
                line(first, 1, StageDialogueLine.Kind.MUSE, "정답은 달빛이에요")));
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));

        assertThat(roomService.submit(1L, "달빛").getCorrect()).isTrue();
    }

    // ---------- 힌트 ----------

    @Test
    void 힌트는_앞에서부터_하나씩_연다() {
        StageProgress progress = progress(null);
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        given(stageHintRepository.findTexts(1L)).willReturn(List.of("힌트1", "힌트2"));

        assertThat(roomService.openHint(1L).getOpened()).containsExactly("힌트1");
        assertThat(roomService.openHint(1L).getOpened()).containsExactly("힌트1", "힌트2");
        assertThatThrownBy(() -> roomService.openHint(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NO_MORE_HINTS);
    }

    // ---------- 방 이미지 ----------

    @Test
    void 지금_방의_이미지만_받는다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));
        StageImageRepository.Content content = org.mockito.Mockito.mock(StageImageRepository.Content.class);
        given(stageImageRepository.findContent(1L, 2)).willReturn(Optional.of(content));

        assertThat(roomService.image(1L, 2)).isSameAs(content);
    }

    @Test
    void 지금_방에_없는_번호면_ROOM_012() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));
        assertThatThrownBy(() -> roomService.image(1L, StageImage.REWARD))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_NOT_FOUND);

        assertThatThrownBy(() -> roomService.image(1L, 9))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_NOT_FOUND);
    }

    @Test
    void 진행_중인_방이_없으면_이미지도_못_받는다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.image(1L, 1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NO_ROOM_IN_PROGRESS);
        verify(stageImageRepository, never()).findContent(anyLong(), org.mockito.ArgumentMatchers.anyInt());
    }

    // ---------- 해독할 글 (3·5단계, V14) ----------

    @Test
    void 해독할_글은_묶음_줄_그림_칸으로_내려주고_해독문은_담지_않는다() {
        ReflectionTestUtils.setField(first, "stageType", StageType.PUZZLE);
        ReflectionTestUtils.setField(first, "inscription", "me water eye\n\nday light:ban");
        ReflectionTestUtils.setField(first, "truth", "해독문");
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getInscription()).hasSize(2);
        assertThat(room.getInscription().get(1).get(0))
                .extracting(t -> t.getIcon() + ":" + t.getMark())
                .containsExactly("day:null", "light:ban");
        assertThat(room.toString()).doesNotContain("해독문");
    }

    @Test
    void 해독할_글이_없는_방은_빈_목록() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        assertThat(roomService.currentRoom(1L).getInscription()).isEmpty();
    }

    @Test
    void 퍼즐_방을_맞히면_해독문을_공개하고_틀리면_담지_않는다() {
        ReflectionTestUtils.setField(first, "stageType", StageType.PUZZLE);
        ReflectionTestUtils.setField(first, "inscription", "me water eye");
        ReflectionTestUtils.setField(first, "truth", "해독문");
        givenLocked(progress(null));

        assertThat(roomService.submit(1L, "별빛").getTruth()).isNull();
        given(stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(1, 1)).willReturn(Optional.of(second));
        assertThat(roomService.submit(1L, "달빛").getTruth()).isEqualTo("해독문");
    }

    // ---------- 준비 중인 방 (V16) ----------

    @Test
    void 준비_중인_방은_일반_회원에게_어느_방인지만_알려_주고_쓰지_못하게_한다() {
        first.markPreparing(NOW);
        StageProgress progress = progress(null);
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getPreparing()).isTrue();
        assertThat(room.getStage().getStageNo()).isEqualTo(1);
        assertThat(room.getPuzzle()).isNull();
        assertThat(room.getHints()).isNull();
        assertThatThrownBy(() -> roomService.submit(1L, "달빛"))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.ROOM_PREPARING);
        assertThatThrownBy(() -> roomService.openHint(1L))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.ROOM_PREPARING);
        verify(answerAttemptRepository, never()).save(any());
    }

    @Test
    void 테스트_계정과_관리자는_준비_중인_방도_그대로_푼다() {
        first.markPreparing(NOW);
        Member tester = Member.signup("aa9", "aa9@test.local", "hash", "tester");
        ReflectionTestUtils.setField(tester, "id", 1L);
        StageProgress progress = StageProgress.start(tester, first, NOW.minusDays(1));
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getPreparing()).isTrue();
        assertThat(room.getPuzzle()).isEqualTo("퍼즐 본문");
        assertThat(RoomGate.canTest(tester)).isTrue();
        assertThat(RoomGate.canTest(member)).isFalse();
    }

    @Test
    void 공개된_방은_준비_중이_아니다() {
        first.markPreparing(NOW);
        first.publish();
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getPreparing()).isFalse();
        assertThat(room.getPuzzle()).isEqualTo("퍼즐 본문");
        assertThat(first.getPreparingSince()).isNull();
    }

    // ---------- 숫자만 넣는 빈칸 ----------

    @Test
    void 허용_표현이_모두_숫자인_빈칸만_숫자_빈칸으로_알려준다() {
        ReflectionTestUtils.setField(first, "answerTemplate", "{1}시 {2}분 {3}");
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));
        given(stageAnswerRepository.findBlankAnswers(1L)).willReturn(List.of(
                blank(1, "7"), blank(1, "07"), blank(2, "30"), blank(3, "아침"), blank(3, "7")));

        RoomResponse room = roomService.currentRoom(1L);

        assertThat(room.getNumericBlanks()).containsExactly(1, 2);
        assertThat(room.toString()).doesNotContain("아침", "30");
    }

    @Test
    void 빈칸_정답_방이_아니면_숫자_빈칸도_없다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress(null)));

        assertThat(roomService.currentRoom(1L).getNumericBlanks()).isEmpty();
    }
}
