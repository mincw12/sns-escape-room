package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.achievement.Achievement;
import com.single.snsanimal.achievement.AchievementService;
import com.single.snsanimal.puzzle.dto.EndingLetter;
import com.single.snsanimal.puzzle.dto.EndingView;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.puzzle.dto.EquationBoard;
import com.single.snsanimal.puzzle.dto.EquationGuessResponse;
import com.single.snsanimal.puzzle.dto.EquationGuessView;
import com.single.snsanimal.puzzle.dto.NonogramBoard;
import com.single.snsanimal.puzzle.dto.PuzzleAnswerResponse;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import com.single.snsanimal.puzzle.dto.PuzzleGlyph;
import com.single.snsanimal.puzzle.dto.PuzzleStageView;
import com.single.snsanimal.puzzle.dto.PuzzleView;
import com.single.snsanimal.puzzle.dto.SudokuBoard;
import com.single.snsanimal.puzzle.dto.SumsBoard;
import com.single.snsanimal.stage.RoomGate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 퍼즐 테마 플레이 (PLAN.md 6-6). 판정은 PuzzleRules, 여기서는 권한 · 진행 · 4단계 문제 · 화면 모습을 맡는다.
 * - 지금 단계만 풀 수 있고, 맞히면 다음 단계로. 틀려도 벌점 없이 다시 낸다 (1~3단계)
 * - 4단계: 문제 하나에 기회 n번 (서버가 센다). 다 쓰면 새 문제로. 나온 문제는 다시 내지 않다가 다 나오면 처음부터
 * - 공개 전 묶음은 관리자 · 테스트 계정만 (없는 퍼즐처럼 PUZZLE_001)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PuzzleService {

    private final PuzzleSetRepository setRepository;
    private final PuzzlePlayRepository playRepository;
    private final EquationRoundRepository roundRepository;
    private final EquationGuessRepository guessRepository;
    private final MemberRepository memberRepository;
    private final PuzzleContentReader contentReader;
    private final ProblemPicker problemPicker;
    private final Clock clock;
    private final com.single.snsanimal.escape.ThemeAccess themeAccess;
    private final AchievementService achievements;

    private LocalDateTime seoulNow() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneId.of("Asia/Seoul"));
    }

    public EndingView unlock(Long memberId, Long setId, String code) {
        if (code == null || !code.matches("[0-9]{4}")) {
            throw new BusinessException(ErrorCode.PUZZLE_INVALID_ANSWER);
        }
        PuzzleSet set = setRepository.findById(setId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PUZZLE_SET_NOT_FOUND));
        assertCanPlay(memberId, set);
        PuzzleContent content = contentReader.read(set);
        var ending = content.getEquation().getEnding();
        if (ending == null || setRepository.countNamelessTheme(set.getThemeId()) == 0) {
            throw new BusinessException(ErrorCode.PUZZLE_SET_NOT_FOUND);
        }
        // 여러 탭에서 동시에 제출해도 회원별 횟수와 업적은 같은 트랜잭션에서 한 번만 반영한다.
        PuzzlePlay play = playRepository.findLockedBySetIdAndMemberId(setId, memberId)
                .filter(PuzzlePlay::isCleared)
                .orElseThrow(() -> new BusinessException(ErrorCode.PUZZLE_STAGE_LOCKED));
        LocalDateTime now = seoulNow();
        if (play.tryEnding(now, ending.getCode().equals(code))) {
            achievements.grant(memberId, Achievement.NAMELESS_HIDDEN, now);
        }
        return endingView(play, content, now);
    }

    private EndingView endingView(PuzzlePlay play, PuzzleContent content, LocalDateTime now) {
        int remaining = play.remaining(now.toLocalDate());
        if (play.getEndingOpenedAt() == null) return new EndingView(false, remaining, List.of());
        var ending = content.getEquation().getEnding();
        // 성공한 뒤에만 문구 순서의 네 글자와 나머지 여섯 글자를 내려준다.
        String digits = ending.getCode() + "0123456789";
        List<EndingLetter> letters = digits.chars().distinct().mapToObj(ch -> {
            int n = ch - '0';
            String key = content.getValues().entrySet().stream()
                    .filter(e -> e.getValue() == n).findFirst().orElseThrow().getKey();
            return new EndingLetter(key, n);
        }).toList();
        return new EndingView(true, remaining, letters);
    }

    /** 시작 · 이어 하기 (진행이 없으면 1단계부터) */
    public PuzzleView start(Long memberId, Long setId) {
        Ctx ctx = load(memberId, setId);
        return view(ctx);
    }

    public PuzzleAnswerResponse answerSudoku(Long memberId, Long setId, List<String> cells) {
        return answer(memberId, setId, 1, ctx -> PuzzleRules.sudoku(ctx.content, cells));
    }

    public PuzzleAnswerResponse answerOrder(Long memberId, Long setId, List<String> order) {
        return answer(memberId, setId, 2, ctx -> PuzzleRules.order(ctx.content, order));
    }

    public PuzzleAnswerResponse answerNonogram(Long memberId, Long setId, List<List<Boolean>> cells) {
        return answer(memberId, setId, 3, ctx -> PuzzleRules.nonogram(ctx.content, cells));
    }

    private PuzzleAnswerResponse answer(Long memberId, Long setId, int stageNo, Predicate<Ctx> judge) {
        Ctx ctx = load(memberId, setId);
        assertStage(ctx.play, stageNo);
        boolean correct = judge.test(ctx);
        if (correct) {
            ctx.play.advance();
        }
        return new PuzzleAnswerResponse(correct, view(ctx));
    }

    /** 4단계 추측: tokens = 칸마다 문양 키 또는 기호. 칸 수가 다르거나 모르는 키면 PUZZLE_003 */
    public EquationGuessResponse guess(Long memberId, Long setId, List<String> tokens) {
        Ctx ctx = load(memberId, setId);
        assertStage(ctx.play, PuzzleRules.LAST_STAGE);
        EquationRound round = currentRound(ctx);
        if (!round.isPlaying()) {
            throw new BusinessException(ErrorCode.PUZZLE_ROUND_OVER);
        }
        List<String> answer = PuzzleRules.cells(ctx.content.getEquation().getProblems().get(round.getProblemNo()));
        List<String> guess = tokens == null ? null : PuzzleRules.toCells(ctx.content.getValues(), tokens);
        if (guess == null || guess.size() != answer.size()) {
            throw new BusinessException(ErrorCode.PUZZLE_INVALID_ANSWER);
        }
        List<String> result = PuzzleRules.judge(answer, guess);
        guessRepository.save(EquationGuess.of(round.getId(), tokens, result));
        boolean allGreen = result.stream().allMatch("G"::equals);
        round.use(allGreen);
        if (allGreen) {
            ctx.play.clear(LocalDateTime.now(clock));
        }
        return new EquationGuessResponse(result, view(ctx));
    }

    /** 4단계: 기회를 다 쓴 뒤 새 문제로. 아직 푸는 문제가 있으면 PUZZLE_005 */
    public PuzzleView nextProblem(Long memberId, Long setId) {
        Ctx ctx = load(memberId, setId);
        assertStage(ctx.play, PuzzleRules.LAST_STAGE);
        List<EquationRound> rounds = roundRepository.findByPlayIdOrderByIdAsc(ctx.play.getId());
        if (!rounds.isEmpty() && !EquationRound.FAILED.equals(rounds.get(rounds.size() - 1).getStatus())) {
            throw new BusinessException(ErrorCode.PUZZLE_ROUND_ACTIVE);
        }
        newRound(ctx, rounds);
        return view(ctx);
    }

    // ---------------------------------------------------------------- 진행

    private record Ctx(PuzzleSet set, PuzzleContent content, PuzzlePlay play) {
    }

    private Ctx load(Long memberId, Long setId) {
        PuzzleSet set = setRepository.findById(setId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PUZZLE_SET_NOT_FOUND));
        assertCanPlay(memberId, set);
        PuzzleContent content = contentReader.read(set);
        PuzzlePlay play = playRepository.findBySetIdAndMemberId(setId, memberId)
                .orElseGet(() -> playRepository.save(PuzzlePlay.start(setId, memberId)));
        return new Ctx(set, content, play);
    }

    private void assertCanPlay(Long memberId, PuzzleSet set) {
        if (set.isReleased() && themeAccess.canSee(memberId, set.getThemeId())) { // 숨긴 테마(V27)는 관리자 · 테스트 계정만
            return;
        }
        Member member = memberRepository.findById(memberId).orElse(null);
        if (member == null || !RoomGate.canTest(member)) {
            throw new BusinessException(ErrorCode.PUZZLE_SET_NOT_FOUND);
        }
    }

    /** 다 깼거나 지금 단계가 아니면 PUZZLE_002 */
    private static void assertStage(PuzzlePlay play, int stageNo) {
        if (play.isCleared() || play.getCurrentStage() != stageNo) {
            throw new BusinessException(ErrorCode.PUZZLE_STAGE_LOCKED);
        }
    }

    /** 지금 문제 (마지막 판). 아직 없으면 새로 고른다 */
    private EquationRound currentRound(Ctx ctx) {
        List<EquationRound> rounds = roundRepository.findByPlayIdOrderByIdAsc(ctx.play.getId());
        return rounds.isEmpty() ? newRound(ctx, rounds) : rounds.get(rounds.size() - 1);
    }

    /** 아직 안 나온 문제 중 하나. 다 나왔으면 처음부터 (방금 문제는 빼고) */
    private EquationRound newRound(Ctx ctx, List<EquationRound> rounds) {
        int count = ctx.content.getEquation().getProblems().size();
        if (count == 0) {
            throw new BusinessException(ErrorCode.PUZZLE_NOT_READY);
        }
        Set<Integer> seen = rounds.stream().map(EquationRound::getProblemNo).collect(Collectors.toSet());
        List<Integer> candidates = IntStream.range(0, count).filter(i -> !seen.contains(i)).boxed().toList();
        if (candidates.isEmpty()) {
            Integer last = rounds.isEmpty() ? null : rounds.get(rounds.size() - 1).getProblemNo();
            candidates = IntStream.range(0, count).filter(i -> count == 1 || last == null || i != last).boxed().toList();
        }
        int problemNo = problemPicker.pick(candidates);
        return roundRepository.save(EquationRound.start(ctx.play.getId(), problemNo, ctx.content.getEquation().getAttempts()));
    }

    // ---------------------------------------------------------------- 화면

    private PuzzleView view(Ctx ctx) {
        PuzzlePlay play = ctx.play;
        PuzzleContent c = ctx.content;
        int now = play.getCurrentStage();
        boolean cleared = play.isCleared();
        List<PuzzleStageView> stages = PuzzleRules.STAGES.stream().map(s -> new PuzzleStageView(s.stageNo(), s.type(),
                s.stageNo() < now || cleared ? "SOLVED" : s.stageNo() == now ? "NOW" : "LOCKED")).toList();
        // 0 문양은 3단계부터 보인다 (처음 보는 문양이 0 이라는 걸 알아채는 게 재미)
        String zero = PuzzleRules.zeroKey(c);
        List<PuzzleGlyph> glyphs = c.getGlyphs().stream()
                .filter(g -> now >= 3 || cleared || !g.getKey().equals(zero)).toList();
        if (cleared) {
            EndingView ending = c.getEquation().getEnding() != null && setRepository.countNamelessTheme(ctx.set.getThemeId()) > 0
                    ? endingView(play, c, seoulNow()) : null;
            return new PuzzleView(ctx.set.getId(), ctx.set.getTitle(), now, true, stages, glyphs, null, null, null, null, ending);
        }
        return new PuzzleView(ctx.set.getId(), ctx.set.getTitle(), now, false, stages, glyphs,
                now == 1 ? new SudokuBoard(c.getSudoku().getPuzzle()) : null,
                now == 2 ? new SumsBoard(c.getSums().getGrid(), c.getSums().getRowSums(), c.getSums().getColSums(),
                        PuzzleRules.orderKeys(c)) : null,
                now == 3 ? new NonogramBoard(c.getNonogram().getRows(), c.getNonogram().getCols()) : null,
                now == 4 ? equationBoard(ctx) : null, null);
    }

    private EquationBoard equationBoard(Ctx ctx) {
        EquationRound round = currentRound(ctx);
        List<String> answer = PuzzleRules.cells(ctx.content.getEquation().getProblems().get(round.getProblemNo()));
        List<EquationGuessView> guesses = new ArrayList<>();
        guessRepository.findByRoundIdOrderByIdAsc(round.getId())
                .forEach(g -> guesses.add(new EquationGuessView(g.tokenList(), g.resultList())));
        return new EquationBoard(answer.size(), ctx.content.getEquation().getAttempts(), round.getAttemptsLeft(),
                round.getStatus(), guesses, ctx.content.getEquation().getKeyboard(), PuzzleRules.SYMBOLS);
    }
}
