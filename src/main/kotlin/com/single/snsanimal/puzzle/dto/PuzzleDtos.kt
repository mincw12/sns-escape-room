package com.single.snsanimal.puzzle.dto

import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

/**
 * 퍼즐 한 판의 지금 모습 (PLAN.md 6-6). 문양 값은 히든 엔딩을 연 뒤에만 공개한다.
 * glyphs = 지금까지 열린 단계에 나오는 문양만 (0 문양은 3단계부터)
 */
data class PuzzleView(
    val setId: Long,
    val title: String,
    val currentStage: Int,
    val cleared: Boolean,
    val stages: List<PuzzleStageView>,
    val glyphs: List<PuzzleGlyph>,
    /** 지금 단계의 판 (다 깼으면 null) — 종류에 맞는 것 하나만 */
    val sudoku: SudokuBoard?,
    val sums: SumsBoard?,
    val nonogram: NonogramBoard?,
    val equation: EquationBoard?,
    val ending: EndingView?,
)

data class EndingRequest(val code: String)
data class EndingLetter(val key: String, val digit: Int)
data class EndingView(val opened: Boolean, val remainingToday: Int, val letters: List<EndingLetter>)

/** 단계 칸: state = SOLVED 깼음 / NOW 지금 / LOCKED 아직 */
data class PuzzleStageView(val stageNo: Int, val type: String, val state: String)

/** 1단계: 81칸 (문양 키 또는 '.') */
data class SudokuBoard(val puzzle: String)

/** 2단계: 3×3 문양 · 줄 · 열의 합(문양 키). keys = 줄 세울 문양 9개 (값과 상관없는 순서) */
data class SumsBoard(val grid: List<String>, val rowSums: List<String>, val colSums: List<String>, val keys: List<String>)

/** 3단계: 줄 · 열 단서 (단서 하나 = 문양 키 문자열) */
data class NonogramBoard(val rows: List<List<String>>, val cols: List<List<String>>)

/**
 * 4단계 수식 신호등의 지금 문제. status = PLAYING 추측 중 / FAILED 기회를 다 씀 (새 문제로) / CLEARED 맞힘.
 * length = 칸 수, keyboard = 문양 자판 순서 (값 순서와 다르게 섞여 있다), symbols = 기호 자판
 */
data class EquationBoard(
    val length: Int,
    val attempts: Int,
    val attemptsLeft: Int,
    val status: String,
    val guesses: List<EquationGuessView>,
    val keyboard: List<String>,
    val symbols: List<String>,
)

/** 낸 추측 한 줄: tokens = 칸마다 문양 키 또는 기호, result = 칸마다 G 초록 / Y 노랑 / X 회색 */
data class EquationGuessView(val tokens: List<String>, val result: List<String>)

/** 1 · 2 · 3단계 제출 결과 */
data class PuzzleAnswerResponse(val correct: Boolean, val view: PuzzleView)

/** 4단계 추측 결과: result = 이번 줄의 신호 */
data class EquationGuessResponse(val result: List<String>, val view: PuzzleView)

/** 1단계: 81칸 문양 키 (빈칸은 빈 문자열) */
data class SudokuAnswerRequest(
    @field:NotEmpty @field:Size(max = 81)
    val cells: List<String>?,
)

/** 2단계: 문양 9개를 작은 값부터 */
data class OrderAnswerRequest(
    @field:NotEmpty @field:Size(max = 9)
    val order: List<String>?,
)

/** 3단계: 줄마다 칸 (칠함 true, 세모 · × · 빈칸은 false) */
data class NonogramAnswerRequest(
    @field:NotEmpty @field:Size(max = 30)
    val cells: List<List<Boolean>>?,
)

/** 4단계: 칸마다 문양 키 또는 기호 */
data class EquationGuessRequest(
    @field:NotEmpty @field:Size(max = 30)
    val tokens: List<String>?,
)
