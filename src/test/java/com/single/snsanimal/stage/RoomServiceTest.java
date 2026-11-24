package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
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

    @Mock StageProgressRepository stageProgressRepository;
    @Mock StageRepository stageRepository;
    @Mock StageAnswerRepository stageAnswerRepository;
    @Mock AnswerAttemptRepository answerAttemptRepository;

    RoomService roomService;
    Member member;
    Stage rat;
    Stage ox;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);
        roomService = new RoomService(stageProgressRepository, stageRepository, stageAnswerRepository,
                answerAttemptRepository, clock);
        member = Member.signup("user1", "user1@test.com", "hash", "user1");
        ReflectionTestUtils.setField(member, "id", 1L);
        rat = stage(1L, 1, "RAT", "쥐");
        ox = stage(2L, 2, "OX", "소");
    }

    private static Stage stage(Long id, int no, String code, String name) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "stageNo", no);
        ReflectionTestUtils.setField(stage, "animalCode", code);
        ReflectionTestUtils.setField(stage, "animalName", name);
        ReflectionTestUtils.setField(stage, "title", name + "의 방");
        ReflectionTestUtils.setField(stage, "puzzle", "퍼즐 본문");
        return stage;
    }

    /** 쥐 방 진행 중. windowStartedAt = null 이면 아직 시도한 적 없음 */
    private StageProgress progress(LocalDateTime windowStartedAt) {
        StageProgress progress = StageProgress.start(member, rat, NOW.minusDays(1));
        ReflectionTestUtils.setField(progress, "windowStartedAt", windowStartedAt);
        return progress;
    }

    private void givenLocked(StageProgress progress) {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        given(stageAnswerRepository.findAnswersByStageId(1L)).willReturn(List.of("달빛", "moonlight"));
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

        assertThat(room.getStage().getAnimalCode()).isEqualTo("RAT");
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
        given(stageRepository.findFirstByStageNoGreaterThanOrderByStageNoAsc(1)).willReturn(Optional.of(ox));

        AnswerResultResponse result = roomService.submit(1L, " Moon Light ");

        assertThat(result.getCorrect()).isTrue();
        ArgumentCaptor<AnswerAttempt> attempt = ArgumentCaptor.forClass(AnswerAttempt.class);
        verify(answerAttemptRepository).save(attempt.capture());
        assertThat(attempt.getValue().getSubmitted()).isEqualTo(" Moon Light ");
        assertThat(attempt.getValue().isCorrect()).isTrue();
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
        given(stageAnswerRepository.findAnswersByStageId(1L)).willReturn(List.of());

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
        given(stageRepository.findFirstByStageNoGreaterThanOrderByStageNoAsc(1)).willReturn(Optional.of(ox));

        AnswerResultResponse result = roomService.submit(1L, "달빛");

        assertThat(result.getCorrect()).isTrue();
        assertThat(result.getAttempts()).isNull();
        assertThat(result.getNextStage().getAnimalCode()).isEqualTo("OX");
        assertThat(progress.getStatus()).isEqualTo(StageProgressStatus.ESCAPED);
        assertThat(progress.getEscapedAt()).isEqualTo(NOW);

        // 탈출(UPDATE)을 먼저 flush 한 뒤 다음 방(INSERT) — 회원당 진행 중 방 하나 UNIQUE
        ArgumentCaptor<StageProgress> next = ArgumentCaptor.forClass(StageProgress.class);
        InOrder order = inOrder(stageProgressRepository);
        order.verify(stageProgressRepository).flush();
        order.verify(stageProgressRepository).save(next.capture());
        assertThat(next.getValue().getStage()).isSameAs(ox);
        assertThat(next.getValue().isInProgress()).isTrue();
        assertThat(next.getValue().getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void 마지막_방을_맞히면_다음_방_없이_탈출만_한다() {
        StageProgress progress = progress(null);
        givenLocked(progress);
        given(stageRepository.findFirstByStageNoGreaterThanOrderByStageNoAsc(1)).willReturn(Optional.empty());

        AnswerResultResponse result = roomService.submit(1L, "달빛");

        assertThat(result.getCorrect()).isTrue();
        assertThat(result.getNextStage()).isNull();
        assertThat(progress.getStatus()).isEqualTo(StageProgressStatus.ESCAPED);
        verify(stageProgressRepository, never()).save(any());
    }
}
