package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.puzzle.dto.EndingRequest;
import com.single.snsanimal.puzzle.dto.EndingView;
import com.single.snsanimal.puzzle.dto.EquationGuessRequest;
import com.single.snsanimal.puzzle.dto.EquationGuessResponse;
import com.single.snsanimal.puzzle.dto.NonogramAnswerRequest;
import com.single.snsanimal.puzzle.dto.OrderAnswerRequest;
import com.single.snsanimal.puzzle.dto.PuzzleAnswerResponse;
import com.single.snsanimal.puzzle.dto.PuzzleView;
import com.single.snsanimal.puzzle.dto.SudokuAnswerRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 퍼즐 테마 (PLAN.md 6-6). 문양 값은 히든 엔딩을 연 뒤에만 공개한다.
 * PUZZLE_001 없는 퍼즐 · 공개 전 / PUZZLE_002 지금 단계가 아님 / PUZZLE_003 답 형식이 틀림
 */
@Tag(name = "Puzzle", description = "퍼즐 테마: 문양 스도쿠 · 문양 합 · 문양 로직 · 수식 신호등")
@RestController
@RequestMapping("/api/puzzles")
@RequiredArgsConstructor
public class PuzzleController {

    private final PuzzleService puzzleService;

    @Operation(summary = "클리어 후 자물쇠 확인 (서울 기준 하루 세 번)")
    @PostMapping("/{setId}/ending")
    public EndingView ending(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                             @RequestBody EndingRequest request) {
        return puzzleService.unlock(me.memberId(), setId, request.getCode());
    }

    @Operation(summary = "시작 · 이어 하기", description = "진행이 없으면 1단계부터. 지금 단계의 판과 열린 문양만")
    @PostMapping("/{setId}/play")
    public PuzzleView start(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId) {
        return puzzleService.start(me.memberId(), setId);
    }

    @Operation(summary = "1단계 문양 스도쿠 제출", description = "81칸 문양 키 (빈칸은 빈 문자열). 정답과 똑같으면 다음 단계로")
    @PostMapping("/{setId}/stages/1")
    public PuzzleAnswerResponse sudoku(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                       @Valid @RequestBody SudokuAnswerRequest request) {
        return puzzleService.answerSudoku(me.memberId(), setId, request.getCells());
    }

    @Operation(summary = "2단계 문양 합 제출", description = "문양 9개를 작은 값부터 순서대로")
    @PostMapping("/{setId}/stages/2")
    public PuzzleAnswerResponse order(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                      @Valid @RequestBody OrderAnswerRequest request) {
        return puzzleService.answerOrder(me.memberId(), setId, request.getOrder());
    }

    @Operation(summary = "3단계 문양 로직 제출", description = "줄마다 칸, 칠한 칸만 true (세모 · × · 빈칸은 false)")
    @PostMapping("/{setId}/stages/3")
    public PuzzleAnswerResponse nonogram(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                         @Valid @RequestBody NonogramAnswerRequest request) {
        return puzzleService.answerNonogram(me.memberId(), setId, request.getCells());
    }

    @Operation(summary = "4단계 수식 신호등 추측", description = """
            칸마다 문양 키 또는 기호(+ − × ÷ ^ =). 참인 수식일 필요는 없고 칸 수만 맞으면 된다.
            result = 칸마다 G 초록 · Y 노랑 · X 회색 (초록 먼저, 남은 개수만큼 왼쪽부터 노랑). 기회는 서버가 센다.
            PUZZLE_004 기회를 다 씀 (새 문제로)""")
    @PostMapping("/{setId}/equation/guesses")
    public EquationGuessResponse guess(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                       @Valid @RequestBody EquationGuessRequest request) {
        return puzzleService.guess(me.memberId(), setId, request.getTokens());
    }

    @Operation(summary = "4단계 새 문제", description = "기회를 다 쓴 뒤에만 (나온 문제는 다시 내지 않다가 다 나오면 처음부터). PUZZLE_005 아직 푸는 문제가 있음")
    @PostMapping("/{setId}/equation/next")
    public PuzzleView next(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId) {
        return puzzleService.nextProblem(me.memberId(), setId);
    }
}
