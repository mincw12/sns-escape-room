package com.single.snsanimal.puzzle.dto

/**
 * 퍼즐 묶음 하나의 내용 전부 (puzzle_set.content JSON, PLAN.md 6-6). 정답이 들어 있어 서버만 읽는다 — 화면에는 PuzzleView 로만.
 * 숫자는 화면에 나오지 않는다: 판 · 단서 · 자판은 모두 문양 키(대문자 한 글자)로만 적는다.
 *
 * - glyphs   : 문양 (키 + SVG 속 내용). 0 을 뜻하는 문양은 3단계에서 처음 보인다
 * - values   : 문양 키 → 값 0~9 (비공개, 2단계의 답)
 * - sudoku   : 1단계. puzzle = 81칸 (문양 키 또는 '.'), solution = 81칸
 * - sums     : 2단계. 3×3 문양 + 줄마다 합 (문양 키로, 두 자리면 두 글자)
 * - nonogram : 3단계. 줄 단서 (단서 하나 = 문양 키 문자열), answer = 칸마다 '1' 칠함 / '0'
 * - equation : 4단계. problems = 참인 수식 (비공개, 숫자와 + − × ÷ ^ =), attempts = 한 문제의 기회, keyboard = 문양 자판 순서
 */
data class PuzzleContent @JvmOverloads constructor(
    val title: String,
    val glyphs: List<PuzzleGlyph>,
    val values: Map<String, Int>,
    val sudoku: SudokuContent,
    val sums: SumsContent,
    val nonogram: NonogramContent,
    val equation: EquationContent,
    /** 스포 필터 낱말 (V35, 2~50자 · 50개까지). 전체 게시판 · 함께 푸는 방 · 관리자 방에서 아직 안 끝낸 사람의 글에 건다. 화면에는 내려주지 않는다 */
    val spoilerWords: List<String>? = null,
)

/** 문양 하나. svg = <svg viewBox="0 0 24 24"> 안에 들어갈 path · circle 등 (화면이 허용한 요소 · 속성만 그린다) */
data class PuzzleGlyph(val key: String, val svg: String)

data class SudokuContent(val puzzle: String, val solution: String)

/** grid = 줄마다 문양 키 3개, rowSums · colSums = 줄 · 열의 합을 문양 키로 (두 자리 합이면 두 글자) */
data class SumsContent(val grid: List<String>, val rowSums: List<String>, val colSums: List<String>)

/** rows · cols = 줄마다 단서 목록 (단서 하나 = 문양 키 문자열, 0 이면 0 문양 하나), answer = 줄 순서대로 '1'/'0' */
data class NonogramContent(val rows: List<List<String>>, val cols: List<List<String>>, val answer: String)

data class EquationContent @JvmOverloads constructor(
    val problems: List<String>,
    val attempts: Int = 10,
    val keyboard: List<String>,
    val ending: EndingContent? = null,
)

@com.fasterxml.jackson.annotation.JsonIgnoreProperties("hanja")
data class EndingContent(val code: String)
