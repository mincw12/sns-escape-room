package com.single.snsanimal.admin;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.puzzle.PuzzleService;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 퍼즐 체험 (/admin/themes/puzzle-preview/{setId}, PLAN.md 6-7): /api/puzzles/** 와 같은 모양으로, 관리자 본인 대신
 * 그 관리자의 그림자 계정으로 부른다 → 관리자 본인의 진행은 그대로, 준비 중인 퍼즐도 된다.
 * 비밀번호 재확인은 없다 (/api/admin/preview/** 는 AdminWebConfig 에서 뺀다)
 */
@Tag(name = "Admin - Preview", description = "관리자: 퍼즐 미리 체험 (내 진행과 분리)")
@RestController
@RequestMapping("/api/admin/preview/puzzles/{setId}")
@RequiredArgsConstructor
public class AdminPuzzlePreviewController {

    private final AdminPreviewService previewService;
    private final PuzzleService puzzleService;

    private Long sandbox(AuthMember me) {
        return previewService.mysterySandbox(me.memberId());
    }

    @Operation(summary = "체험: 처음부터", description = "그림자 계정의 이 퍼즐 진행 · 4단계 기록을 지운다")
    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId) {
        previewService.resetPuzzle(me.memberId(), setId);
    }

    @Operation(summary = "체험: 시작 · 이어 하기")
    @PostMapping("/play")
    public PuzzleView start(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId) {
        return puzzleService.start(sandbox(me), setId);
    }

    @Operation(summary = "체험: 1단계 제출")
    @PostMapping("/stages/1")
    public PuzzleAnswerResponse sudoku(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                       @Valid @RequestBody SudokuAnswerRequest request) {
        return puzzleService.answerSudoku(sandbox(me), setId, request.getCells());
    }

    @Operation(summary = "체험: 2단계 제출")
    @PostMapping("/stages/2")
    public PuzzleAnswerResponse order(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                      @Valid @RequestBody OrderAnswerRequest request) {
        return puzzleService.answerOrder(sandbox(me), setId, request.getOrder());
    }

    @Operation(summary = "체험: 3단계 제출")
    @PostMapping("/stages/3")
    public PuzzleAnswerResponse nonogram(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                         @Valid @RequestBody NonogramAnswerRequest request) {
        return puzzleService.answerNonogram(sandbox(me), setId, request.getCells());
    }

    @Operation(summary = "체험: 4단계 추측")
    @PostMapping("/equation/guesses")
    public EquationGuessResponse guess(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                       @Valid @RequestBody EquationGuessRequest request) {
        return puzzleService.guess(sandbox(me), setId, request.getTokens());
    }

    @Operation(summary = "체험: 4단계 새 문제")
    @PostMapping("/equation/next")
    public PuzzleView next(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId) {
        return puzzleService.nextProblem(sandbox(me), setId);
    }

    @Operation(summary = "체험: 클리어 후 자물쇠")
    @PostMapping("/ending")
    public EndingView ending(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                             @RequestBody EndingRequest request) {
        return puzzleService.unlock(sandbox(me), setId, request.getCode());
    }
}
