package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.achievement.Achievement;
import com.single.snsanimal.achievement.AchievementService;
import com.single.snsanimal.puzzle.dto.EndingContent;
import com.single.snsanimal.puzzle.dto.EquationContent;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.puzzle.dto.EquationGuessResponse;
import com.single.snsanimal.puzzle.dto.PuzzleAnswerResponse;
import com.single.snsanimal.puzzle.dto.PuzzleGlyph;
import com.single.snsanimal.puzzle.dto.PuzzleView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 퍼즐 테마 진행 · 4단계 문제 (가짜 예시 퍼즐, 저장소는 목) */
@ExtendWith(MockitoExtension.class)
class PuzzleServiceTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 12, 0);

    @Mock PuzzleSetRepository setRepository;
    @Mock com.single.snsanimal.escape.ThemeAccess themeAccess;
    @Mock PuzzlePlayRepository playRepository;
    @Mock EquationRoundRepository roundRepository;
    @Mock EquationGuessRepository guessRepository;
    @Mock MemberRepository memberRepository;
    @Mock PuzzleContentReader contentReader;
    @Mock ProblemPicker problemPicker;
    @Mock AchievementService achievements;
    PuzzleService service;

    PuzzleSet set;
    PuzzlePlay play;
    final List<EquationRound> rounds = new ArrayList<>();
    final List<EquationGuess> guesses = new ArrayList<>();

    private static <T> T id(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    @BeforeEach
    void setUp() {
        service = new PuzzleService(setRepository, playRepository, roundRepository, guessRepository, memberRepository,
                contentReader, problemPicker, Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL), themeAccess, achievements);
        lenient().when(themeAccess.canSee(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong())).thenReturn(true);
        set = id(PuzzleSet.of(5L, "예시 퍼즐", "{}", true), 1L);
        play = id(PuzzlePlay.start(1L, 7L), 100L);
        lenient().when(setRepository.findById(1L)).thenReturn(Optional.of(set));
        lenient().when(contentReader.read(set)).thenReturn(PuzzleFixtures.content());
        lenient().when(playRepository.findBySetIdAndMemberId(1L, 7L)).thenReturn(Optional.of(play));
        // 4단계: 문제 · 추측을 목록에 쌓는다
        lenient().when(roundRepository.findByPlayIdOrderByIdAsc(100L)).thenAnswer(inv -> List.copyOf(rounds));
        lenient().when(roundRepository.save(any(EquationRound.class))).thenAnswer(inv -> {
            EquationRound r = id(inv.getArgument(0), 200L + rounds.size());
            rounds.add(r);
            return r;
        });
        lenient().when(guessRepository.save(any(EquationGuess.class))).thenAnswer(inv -> {
            EquationGuess g = id(inv.getArgument(0), 300L + guesses.size());
            guesses.add(g);
            return g;
        });
        lenient().when(guessRepository.findByRoundIdOrderByIdAsc(any())).thenAnswer(inv ->
                guesses.stream().filter(g -> g.getRoundId().equals(inv.getArgument(0))).toList());
    }

    private static List<String> split(String s) {
        return Arrays.stream(s.split("")).toList();
    }

    private void withLock() {
        var c = PuzzleFixtures.content();
        var q = c.getEquation();
        var ending = new EndingContent("0123");
        given(contentReader.read(set)).willReturn(c.copy(c.getTitle(), c.getGlyphs(), c.getValues(),
                c.getSudoku(), c.getSums(), c.getNonogram(),
                new EquationContent(q.getProblems(), q.getAttempts(), q.getKeyboard(), ending), null));
        given(setRepository.countNamelessTheme(5L)).willReturn(1);
        given(playRepository.findLockedBySetIdAndMemberId(1L, 7L)).willReturn(Optional.of(play));
    }

    @Test
    void 클리어_전과_잘못된_입력은_잠금에_영향이_없다() {
        withLock();
        assertError(() -> service.unlock(7L, 1L, "0123"), ErrorCode.PUZZLE_STAGE_LOCKED);
        play.clear(NOW);
        assertError(() -> service.unlock(7L, 1L, "123"), ErrorCode.PUZZLE_INVALID_ANSWER);
        assertThat(service.start(7L, 1L).getEnding().getRemainingToday()).isEqualTo(3);
        verifyNoInteractions(achievements);
    }

    @Test
    void 자정이_지나면_시도_가능하고_이미_열린_엔딩은_유지된다() {
        withLock();
        play.clear(NOW.minusDays(1));
        for (int i = 0; i < 3; i++) play.tryEnding(NOW.toLocalDate().atStartOfDay().minusSeconds(1), false);
        assertThat(service.unlock(7L, 1L, "0123").getOpened()).isTrue();
        assertThat(service.unlock(7L, 1L, "0123").getRemainingToday()).isEqualTo(2);
        assertThat(service.start(7L, 1L).getEnding().getLetters()).hasSize(10);
        verify(achievements).grant(7L, Achievement.NAMELESS_HIDDEN, NOW);
    }

    @Test
    void 세번_실패하면_정답도_열리지_않으며_문자정보는_보내지_않는다() {
        withLock();
        play.clear(NOW);
        for (int i = 2; i >= 0; i--) {
            var result = service.unlock(7L, 1L, "9876");
            assertThat(result.getRemainingToday()).isEqualTo(i);
            assertThat(result.getLetters()).isEmpty();
        }
        assertThat(service.unlock(7L, 1L, "0123").getOpened()).isFalse();
        verifyNoInteractions(achievements);
    }

    private void atStage(int stageNo) {
        ReflectionTestUtils.setField(play, "currentStage", stageNo);
    }

    private static void assertError(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(code);
    }

    @Test
    void 처음이면_1단계부터_시작하고_판은_지금_단계만_정답은_없다() {
        given(playRepository.findBySetIdAndMemberId(1L, 8L)).willReturn(Optional.empty());
        given(playRepository.save(any(PuzzlePlay.class))).willAnswer(inv -> id(inv.getArgument(0), 101L));

        PuzzleView view = service.start(8L, 1L);

        assertThat(view.getCurrentStage()).isEqualTo(1);
        assertThat(view.getStages()).extracting("state").containsExactly("NOW", "LOCKED", "LOCKED", "LOCKED");
        assertThat(view.getSudoku().getPuzzle()).isEqualTo(PuzzleFixtures.sudokuPuzzle());
        assertThat(view.getSums()).isNull();
        assertThat(view.toString()).doesNotContain(PuzzleFixtures.sudokuSolution());
        // 0 문양은 3단계부터
        assertThat(view.getGlyphs()).extracting(PuzzleGlyph::getKey).doesNotContain("Z").hasSize(9);
    }

    @Test
    void 맞히면_다음_단계로_틀리면_그대로_지금_단계가_아니면_막는다() {
        PuzzleAnswerResponse wrong = service.answerSudoku(7L, 1L, split(PuzzleFixtures.sudokuPuzzle().replace('.', 'A')));
        assertThat(wrong.getCorrect()).isFalse();
        assertThat(play.getCurrentStage()).isEqualTo(1);

        PuzzleAnswerResponse right = service.answerSudoku(7L, 1L, split(PuzzleFixtures.sudokuSolution()));
        assertThat(right.getCorrect()).isTrue();
        assertThat(right.getView().getCurrentStage()).isEqualTo(2);
        assertThat(right.getView().getSums().getKeys()).hasSize(9);

        assertError(() -> service.answerSudoku(7L, 1L, split(PuzzleFixtures.sudokuSolution())), ErrorCode.PUZZLE_STAGE_LOCKED);
        assertError(() -> service.answerNonogram(7L, 1L, List.of()), ErrorCode.PUZZLE_STAGE_LOCKED);

        assertThat(service.answerOrder(7L, 1L, split("ABCDEFGHI")).getView().getCurrentStage()).isEqualTo(3);
        PuzzleView stage3 = service.start(7L, 1L);
        assertThat(stage3.getGlyphs()).extracting(PuzzleGlyph::getKey).contains("Z"); // 0 문양이 처음 보인다
        assertThat(stage3.getNonogram().getRows()).hasSize(3);
    }

    @Test
    void 공개_전_퍼즐은_일반_회원에게_없는_퍼즐이고_테스트_계정은_된다() {
        ReflectionTestUtils.setField(set, "released", false);
        Member normal = Member.signup("user1", "user1@example.com", "hash", "일반");
        given(memberRepository.findById(7L)).willReturn(Optional.of(normal));
        assertError(() -> service.start(7L, 1L), ErrorCode.PUZZLE_SET_NOT_FOUND);

        ReflectionTestUtils.setField(normal, "role", MemberRole.ADMIN);
        assertThat(service.start(7L, 1L).getCurrentStage()).isEqualTo(1);
    }

    @Test
    void 수식_신호등은_칸마다_신호를_주고_맞히면_다_깬다() {
        atStage(4);
        given(problemPicker.pick(anyList())).willReturn(0); // 1+1=2

        PuzzleView view = service.start(7L, 1L);
        assertThat(view.getEquation().getLength()).isEqualTo(5);
        assertThat(view.getEquation().getAttemptsLeft()).isEqualTo(3);
        assertThat(view.getEquation().getKeyboard()).hasSize(10);
        assertThat(view.toString()).doesNotContain("1+1=2");

        EquationGuessResponse first = service.guess(7L, 1L, List.of("A", "×", "A", "×", "A"));
        assertThat(first.getResult()).containsExactly("G", "X", "G", "X", "X");
        assertThat(first.getView().getEquation().getAttemptsLeft()).isEqualTo(2);
        assertThat(first.getView().getEquation().getGuesses()).singleElement()
                .satisfies(g -> assertThat(g.getTokens()).containsExactly("A", "×", "A", "×", "A"));

        EquationGuessResponse win = service.guess(7L, 1L, List.of("A", "+", "A", "=", "B"));
        assertThat(win.getResult()).containsOnly("G");
        assertThat(play.isCleared()).isTrue();
        assertThat(play.getClearedAt()).isEqualTo(NOW);
        assertThat(win.getView().getCleared()).isTrue();
        assertThat(win.getView().getStages()).extracting("state").containsOnly("SOLVED");
    }

    @Test
    void 칸_수가_다르거나_숫자를_직접_보내면_형식_오류() {
        atStage(4);
        given(problemPicker.pick(anyList())).willReturn(0);

        assertError(() -> service.guess(7L, 1L, List.of("A", "+", "A")), ErrorCode.PUZZLE_INVALID_ANSWER);
        assertError(() -> service.guess(7L, 1L, List.of("1", "+", "1", "=", "2")), ErrorCode.PUZZLE_INVALID_ANSWER);
        assertThat(rounds.get(0).getAttemptsLeft()).isEqualTo(3); // 기회를 쓰지 않는다
    }

    @Test
    void 기회를_다_쓰면_더_못_내고_새_문제는_아직_안_나온_문제에서_고른다() {
        atStage(4);
        given(problemPicker.pick(anyList())).willAnswer(inv -> ((List<Integer>) inv.getArgument(0)).get(0));
        List<String> wrongGuess = List.of("B", "+", "B", "=", "D"); // 2+2=4 (정답 1+1=2 아님)

        service.guess(7L, 1L, wrongGuess);
        service.guess(7L, 1L, wrongGuess);
        EquationGuessResponse last = service.guess(7L, 1L, wrongGuess);
        assertThat(last.getView().getEquation().getStatus()).isEqualTo("FAILED");
        assertThat(last.getView().getEquation().getAttemptsLeft()).isZero();
        assertError(() -> service.guess(7L, 1L, wrongGuess), ErrorCode.PUZZLE_ROUND_OVER);

        PuzzleView next = service.nextProblem(7L, 1L);
        assertThat(rounds).extracting(EquationRound::getProblemNo).containsExactly(0, 1); // 나온 문제(0)는 빼고
        assertThat(next.getEquation().getStatus()).isEqualTo("PLAYING");
        assertThat(next.getEquation().getAttemptsLeft()).isEqualTo(3);
        assertThat(next.getEquation().getGuesses()).isEmpty();
        assertError(() -> service.nextProblem(7L, 1L), ErrorCode.PUZZLE_ROUND_ACTIVE); // 아직 푸는 중
    }

    @Test
    void 문제가_다_나오면_처음부터_고르되_방금_문제는_뺀다() {
        atStage(4);
        for (int i = 0; i < 3; i++) {
            EquationRound r = id(EquationRound.start(100L, i, 3), 200L + i);
            ReflectionTestUtils.setField(r, "status", EquationRound.FAILED);
            rounds.add(r);
        }
        given(problemPicker.pick(anyList())).willAnswer(inv -> {
            List<Integer> candidates = inv.getArgument(0);
            assertThat(candidates).containsExactly(0, 1); // 방금 문제(2)는 빼고
            return candidates.get(0);
        });

        service.nextProblem(7L, 1L);

        assertThat(rounds.get(3).getProblemNo()).isZero();
    }
}
