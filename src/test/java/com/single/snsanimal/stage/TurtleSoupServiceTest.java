package com.single.snsanimal.stage;

import com.single.snsanimal.stage.dto.SuggestionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.TurtleSoupAskResponse;
import com.single.snsanimal.stage.dto.TurtleSoupHistoryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TurtleSoupServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    /** 테스트의 "지금" = 11월 25일 15:00 → 오늘 0시 = 11월 25일 00:00 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 15, 0);
    private static final LocalDateTime MIDNIGHT = LocalDateTime.of(2026, 11, 25, 0, 0);

    @Mock org.springframework.context.ApplicationEventPublisher events;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock ExpectedQuestionRepository expectedQuestionRepository;
    @Mock TurtleSoupQuestionRepository turtleSoupQuestionRepository;

    TurtleSoupService service;
    Stage stage;
    StageProgress progress;

    @BeforeEach
    void setUp() {
        // 판정관은 실제 구현(예상 질문표)을 쓴다
        service = new TurtleSoupService(stageProgressRepository, expectedQuestionRepository,
                turtleSoupQuestionRepository, new ExpectedQuestionJudge(),
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL), events);
        stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 2L);
        ReflectionTestUtils.setField(stage, "stageType", StageType.TURTLE_SOUP);
        ReflectionTestUtils.setField(stage, "truth", "진상");
        Member member = Member.signup("user1", "user1@test.com", "hash", "user1");
        progress = StageProgress.start(member, stage, NOW.minusDays(1));
    }

    private void givenLocked() {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
    }

    private void givenAskedToday(long count) {
        given(turtleSoupQuestionRepository.countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(1L, 2L, MIDNIGHT))
                .willReturn(count);
    }

    private void givenTable() {
        given(expectedQuestionRepository.findByStage(2L)).willReturn(List.of(
                ExpectedQuestion.of(stage, 1, "등대에 다른 사람이 있었나요?", Verdict.NO),
                ExpectedQuestion.of(stage, 2, "날씨와 관련이 있나요?", Verdict.YES),
                ExpectedQuestion.of(stage, 3, "뮤즈가 한 일인가요?", Verdict.UNANSWERABLE)));
    }

    private void givenSaveSetsTime() {
        given(turtleSoupQuestionRepository.save(any())).willAnswer(inv -> {
            TurtleSoupQuestion saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "createdAt", NOW); // JPA Auditing 대신
            return saved;
        });
    }

    @Test
    void 예상_질문표의_질문은_공백과_문장부호를_무시하고_판정해_기록한다() {
        givenLocked();
        givenAskedToday(0);
        givenTable();
        givenSaveSetsTime();

        TurtleSoupAskResponse result = service.ask(1L, "  날씨와 관련이 있나요 ");

        assertThat(result.getAnswer().getVerdict()).isEqualTo(Verdict.YES);
        assertThat(result.getAnswer().getVerdictText()).isEqualTo("예");
        assertThat(result.getLimit().getRemaining()).isEqualTo(29);
        assertThat(result.toString()).doesNotContain("진상");
    }

    @Test
    void 뮤즈에_관한_질문에는_답할_수_없다고_한다() {
        givenLocked();
        givenAskedToday(0);
        givenTable();
        givenSaveSetsTime();

        assertThat(service.ask(1L, "뮤즈가 한 일인가요?").getAnswer().getVerdictText()).isEqualTo("답할 수 없습니다");
    }

    @Test
    void 판정하지_못한_질문은_기록하지_않는다() {
        givenLocked();
        givenAskedToday(0);
        givenTable();

        assertThatThrownBy(() -> service.ask(1L, "범인은 누구인가요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.JUDGE_UNAVAILABLE);
        verify(turtleSoupQuestionRepository, never()).save(any());
    }

    // ---------- 하루 30번 (PLAN.md 5-6) ----------

    @Test
    void 오늘_30번을_다_쓰면_판정하지_않고_거절한다() {
        givenLocked();
        givenAskedToday(30);

        assertThatThrownBy(() -> service.ask(1L, "등대에 다른 사람이 있었나요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.QUESTION_LIMIT_EXCEEDED);
        verify(expectedQuestionRepository, never()).findByStage(any());
        verify(turtleSoupQuestionRepository, never()).save(any());
    }

    @Test
    void 서른번째_질문은_할_수_있고_남은_횟수는_0() {
        givenLocked();
        givenAskedToday(29);
        givenTable();
        givenSaveSetsTime();

        assertThat(service.ask(1L, "등대에 다른 사람이 있었나요?").getLimit().getRemaining()).isZero();
    }

    @Test
    void 질문_목록에_오늘_남은_횟수를_붙인다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));
        given(turtleSoupQuestionRepository.findByMemberIdAndStageIdOrderByIdAsc(1L, 2L)).willReturn(List.of());
        givenAskedToday(7);

        TurtleSoupHistoryResponse history = service.history(1L);

        assertThat(history.getLimit().getMax()).isEqualTo(30);
        assertThat(history.getLimit().getRemaining()).isEqualTo(23);
        assertThat(history.getAutocomplete()).isFalse();
        assertThat(history.getJudge()).isEqualTo("판정관 ver.3");
        assertThat(history.getAvailableQuestions()).isEmpty(); // 보통 방은 질문 목록을 보여 주지 않는다
    }

    // ---------- 질문 자동완성 방: 연쇄 해금 (2단계, PLAN.md 5-6) ----------

    /** 1 연락을 받았나요(예) ─ 2 문자였나요(예) ─ 3 딸과 관련이 있나요(예). 4 날씨(상관없습니다)는 처음부터 */
    private void givenChainTable() {
        ReflectionTestUtils.setField(stage, "questionAutocomplete", true);
        given(expectedQuestionRepository.findByStage(2L)).willReturn(List.of(
                ExpectedQuestion.of(stage, 1, "연락을 받고 나갔나요?", Verdict.YES, null, List.of("연락", "나갔")),
                ExpectedQuestion.of(stage, 2, "문자였나요?", Verdict.YES, 1),
                ExpectedQuestion.of(stage, 3, "딸과 관련이 있나요?", Verdict.YES, 2),
                ExpectedQuestion.of(stage, 4, "날씨와 관련이 있나요?", Verdict.IRRELEVANT, null)));
    }

    private void givenAsked(String... questions) {
        List<TurtleSoupQuestion> asked = java.util.Arrays.stream(questions)
                .map(q -> TurtleSoupQuestion.of(progress.getMember(), stage, q, Verdict.YES))
                .toList();
        given(turtleSoupQuestionRepository.findByMemberIdAndStageIdOrderByIdAsc(1L, 2L)).willReturn(asked);
    }

    @Test
    void 자동완성_방은_처음에_부모_없는_질문만_보여_주고_판정과_하루_제한은_담지_않는다() {
        givenChainTable();
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));
        givenAsked();

        TurtleSoupHistoryResponse history = service.history(1L);

        assertThat(history.getAutocomplete()).isTrue();
        assertThat(history.getJudge()).isEqualTo("뮤즈");
        assertThat(history.getLimit()).isNull();
        assertThat(history.getAvailableQuestions()).extracting(SuggestionResponse::getText).containsExactly("연락을 받고 나갔나요?", "날씨와 관련이 있나요?");
        assertThat(history.getAvailableQuestions().get(0).getKeywords()).containsExactly("연락", "나갔"); // 화면이 이 낱말로 띄운다
        verify(turtleSoupQuestionRepository, never()).countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(any(), any(), any());
    }

    @Test
    void 질문을_하면_그_아래_질문이_열린다() {
        givenChainTable();
        givenLocked();
        givenAsked();
        givenSaveSetsTime();

        TurtleSoupAskResponse result = service.ask(1L, "연락을 받고 나갔나요");

        assertThat(result.getAnswer().getQuestion()).isEqualTo("연락을 받고 나갔나요?"); // 목록 문장 그대로 기록
        assertThat(result.getLimit()).isNull();
        // 물은 질문은 빠지고, 새로 열린 2번이 들어온다. 3번은 2번을 물어야 열린다
        assertThat(result.getAvailableQuestions()).extracting(SuggestionResponse::getText).containsExactly("문자였나요?", "날씨와 관련이 있나요?");
    }

    @Test
    void 아직_안_열린_질문은_그대로_쳐도_받지_않는다() {
        givenChainTable();
        givenLocked();
        givenAsked("연락을 받고 나갔나요?"); // 2번까지만 열림

        assertThatThrownBy(() -> service.ask(1L, "딸과 관련이 있나요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.QUESTION_NOT_AVAILABLE);
        assertThatThrownBy(() -> service.ask(1L, "범인은 누구인가요?")) // 목록 밖
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.QUESTION_NOT_AVAILABLE);
        verify(turtleSoupQuestionRepository, never()).save(any());
    }

    @Test
    void 자동완성_방은_하루_제한_없이_묻는다() {
        givenChainTable();
        givenLocked();
        givenAsked("연락을 받고 나갔나요?", "문자였나요?");
        givenSaveSetsTime();

        assertThat(service.ask(1L, "딸과 관련이 있나요?").getAnswer().getVerdict()).isEqualTo(Verdict.YES);
        verify(turtleSoupQuestionRepository, never()).countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(any(), any(), any());
    }

    @Test
    void 바다거북_스프_방이_아니면_질문할_수_없다() {
        ReflectionTestUtils.setField(stage, "stageType", StageType.PUZZLE);
        givenLocked();

        assertThatThrownBy(() -> service.ask(1L, "등대에 다른 사람이 있었나요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_TURTLE_SOUP);
    }
}
